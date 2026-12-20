package com.cykit;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 从聊天文本里解析 Carpet（含 Carpet Org Addition / TIS 等分支）finder 的结果行。
 *
 * 实测格式（Carpet Org Addition mc1.21.8 v1.41.x 语言文件）：
 *   en_us item.each  = "Found %3$s in container %2$s at %1$s"
 *   zh_cn item.each  = "在位于%1$s的%2$s中找到了%3$s"
 *   en_us block.each = "Found %2$s %3$s at %1$s"
 *   zh_cn block.each = "在%1$s找到了%2$s个%3$s"
 *   en_us trade.item.each = "Trade %3$s of %2$s at %1$s sells it"
 *   zh_cn trade.item.each = "位于%1$s的%2$s的第%3$s项交易出售该物品"
 *
 * 其中 %1$s 是坐标组件：ComponentUtils.wrapInSquareBrackets(translatable("chat.coordinates", x, y, z))
 * → 聊天里呈现为 "[123, 64, -45]"，开启「可高亮坐标」规则后尾随 " [H]"。
 *
 * 该类不引用任何 Minecraft 类，可直接用 javac 单独编译并自测（见 tools/ParserSelfTest.java）。
 */
public final class FinderParse {

    public enum Kind {
        CONTAINER,
        BLOCK,
        TRADE,
        UNKNOWN
    }

    /** 解析结果 */
    public record Parsed(int x, int y, int z, Kind kind, String label, String count) {
    }

    private static final Pattern COORD = Pattern.compile(
            "\\[\\s*(-?\\d{1,9})\\s*[,，]\\s*(-?\\d{1,9})\\s*[,，]\\s*(-?\\d{1,9})\\s*\\]");

    /** 只认这些行首前缀，避免任意带坐标的聊天行被误判成 finder 结果。 */
    private static final Pattern[] ANCHORS = {
            Pattern.compile("(?i)^found\\b"),
            Pattern.compile("(?i)^trade\\b"),
            Pattern.compile("^在"),
            Pattern.compile("^位于")
    };

    /** 新一轮查找开始 / 查找失败：只看 finder 自己的行首，随便一句“找不到”不会清空高亮。 */
    private static final Pattern[] RESET_LINES = {
            Pattern.compile("(?i)^found\\b.{0,40}\\bnearby containers?\\b"),
            Pattern.compile("(?i)^searching nearby containers?\\b"),
            Pattern.compile("(?i)^could not find\\b"),
            Pattern.compile("(?i)^no\\b.{0,40}\\bfound in range\\b"),
            Pattern.compile("(?i)^too many\\b.{0,40}\\bto count\\b"),
            Pattern.compile("^在周围.{0,20}个?容器中"),
            Pattern.compile("^正在从周围容器中查找"),
            Pattern.compile("^指定范围内"),
            Pattern.compile("^无法统计")
    };

    private static final Pattern FORMAT_CODE = Pattern.compile("§.");
    private static final Pattern WS = Pattern.compile("\\s+");
    private static final Pattern BRACKETS = Pattern.compile("[()（）]");
    private static final Pattern COUNT_PREFIX = Pattern.compile("^(\\d+\\s*(?:个|组))");
    private static final Pattern BEFORE_AT = Pattern.compile("(?i)\\s+at\\s*$");
    private static final Pattern AFTER_AT = Pattern.compile("(?i)^\\s*at\\b\\s*");
    private static final Pattern LEADING_AT = Pattern.compile("(?i)^\\s*at\\s*");

    private static final Pattern EN_ITEM = Pattern.compile("(?i)^found\\s+(.+?)\\s+in\\s+container\\s+(.+)$");
    private static final Pattern ZH_ITEM = Pattern.compile("^在位于.*?的(.+?)(?:中|里)找到(?:了)?(.*)$");
    private static final Pattern ZH_ITEM2 = Pattern.compile("^在(.+?)(?:中|里)找到(?:了)?(.*)$");
    private static final Pattern EN_BLOCK = Pattern.compile("(?i)^found\\s+(.+?)\\s+(.+)$");
    private static final Pattern ZH_BLOCK = Pattern.compile("^在.*?找到(?:了)?(.*)$");
    private static final Pattern EN_TRADE = Pattern.compile("(?i)^trade\\s+(.+?)\\s+of\\s+(.+?)(?:\\s+sells.*)?$");
    private static final Pattern ZH_TRADE = Pattern.compile("^位于.*?的(.+?)的第(.*?)项");

    private FinderParse() {
    }

    /** 去掉格式化码（§x）、不换行空格与首尾空白。 */
    public static String clean(String raw) {
        if (raw == null) {
            return "";
        }
        return FORMAT_CODE.matcher(raw).replaceAll("").replace('\u00a0', ' ').trim();
    }

    /** 该行是否是「新一轮查找 / 查找失败」的标志，用于清空上一批高亮。 */
    public static boolean isNewRun(String line) {
        String s = clean(line);
        if (s.isEmpty() || COORD.matcher(s).find()) {
            return false;
        }
        for (Pattern p : RESET_LINES) {
            if (p.matcher(s).find()) {
                return true;
            }
        }
        return false;
    }

    /** 解析一行 finder 结果；不是结果行返回 null。 */
    public static Parsed parse(String raw) {
        String line = clean(raw);
        if (line.isEmpty()) {
            return null;
        }
        Matcher cm = COORD.matcher(line);
        if (!cm.find() || !anchored(line)) {
            return null;
        }
        int x;
        int y;
        int z;
        try {
            x = Integer.parseInt(cm.group(1));
            y = Integer.parseInt(cm.group(2));
            z = Integer.parseInt(cm.group(3));
        } catch (NumberFormatException e) {
            return null;
        }

        String before = line.substring(0, cm.start());
        String after = line.substring(cm.end());
        // 坐标是英文句子里的宾语时，会残留一个 "at"；中文里是 "位于…的"，不需要额外处理
        before = BEFORE_AT.matcher(before).replaceAll(" ");
        after = AFTER_AT.matcher(after).replaceAll(" ");
        String rest = collapse(before + " " + after);
        rest = rest.replace("[H]", " ").trim();
        rest = BEFORE_AT.matcher(rest).replaceAll("").trim();
        rest = LEADING_AT.matcher(rest).replaceAll("").trim();

        Matcher m;
        if ((m = find(EN_ITEM, rest)) != null) {
            return new Parsed(x, y, z, Kind.CONTAINER, trim(m.group(2)), normCount(m.group(1)));
        }
        if ((m = find(ZH_ITEM, rest)) != null) {
            return new Parsed(x, y, z, Kind.CONTAINER, trim(m.group(1)), normCount(m.group(2)));
        }
        if ((m = find(ZH_ITEM2, rest)) != null && !trim(m.group(1)).isEmpty()) {
            return new Parsed(x, y, z, Kind.CONTAINER, trim(m.group(1)), normCount(m.group(2)));
        }
        if ((m = find(EN_TRADE, rest)) != null) {
            return new Parsed(x, y, z, Kind.TRADE, trim(m.group(2)), normCount(m.group(1)));
        }
        if ((m = find(ZH_TRADE, rest)) != null) {
            return new Parsed(x, y, z, Kind.TRADE, trim(m.group(1)), normCount(m.group(2)));
        }
        if ((m = find(EN_BLOCK, rest)) != null) {
            return new Parsed(x, y, z, Kind.BLOCK, trim(m.group(2)), normCount(m.group(1)));
        }
        if ((m = find(ZH_BLOCK, rest)) != null) {
            String body = trim(m.group(1));
            Matcher cm2 = COUNT_PREFIX.matcher(body);
            String count = cm2.find() ? cm2.group(1) : null;
            String label = count == null ? body : collapse(body.substring(count.length())).trim();
            return new Parsed(x, y, z, Kind.BLOCK, label.isEmpty() ? body : label, count);
        }

        // 结构化格式都不匹配：不当 finder 结果，避免“最近的村庄位于 [x,y,z]”这类系统消息被画框
        return null;
    }

    private static boolean anchored(String line) {
        for (Pattern p : ANCHORS) {
            if (p.matcher(line).find()) {
                return true;
            }
        }
        return false;
    }

    /** 把 "64 items" / "64个" / "3组2个" 规整成短文本。 */
    private static String normCount(String s) {
        if (s == null) {
            return null;
        }
        String t = trim(BRACKETS.matcher(s).replaceAll(" "));
        if (t.isEmpty()) {
            return null;
        }
        if (t.length() > 24) {
            t = t.substring(0, 24);
        }
        return t;
    }

    private static String firstMatch(String s, String regex) {
        Matcher m = Pattern.compile(regex).matcher(s);
        return m.find() ? m.group(1) : null;
    }

    private static Matcher find(Pattern p, String s) {
        Matcher m = p.matcher(s);
        return m.find() ? m : null;
    }

    private static String trim(String s) {
        return s == null ? "" : collapse(s).trim();
    }

    private static String collapse(String s) {
        return WS.matcher(s).replaceAll(" ");
    }
}
