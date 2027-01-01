package com.cykit;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 拼音检索：把中文文本转成整拼/首字母检索键，支持多音字组合与中英混排。
 *
 * <p>读音表来自 {@code assets/cykit/pinyin.txt}（由 pypinyin 数据生成，形如 {@code 铁:tie}），
 * 首次使用时加载，结果按文本缓存。
 */
public final class CykitPinyin {

    /** 单字 → 全部读音（小写无声调、ü 记作 v）。 */
    private static final Map<Character, String[]> TABLE = new HashMap<>();
    /** 文本 → 检索键（整拼 + 首字母，多音字取有限组合）。 */
    private static final Map<String, String[]> CACHE = new ConcurrentHashMap<>();
    private static volatile boolean loaded = false;
    /** 多音字每个字最多保留的读音数。 */
    private static final int MAX_READINGS_PER_CHAR = 4;
    /** 每个文本最多生成的组合数。 */
    private static final int MAX_VARIANTS = 12;

    private CykitPinyin() {
    }

    private static synchronized void ensureLoaded() {
        if (loaded) {
            return;
        }
        loaded = true;
        try (InputStream in = CykitPinyin.class.getResourceAsStream("/assets/cykit/pinyin.txt")) {
            if (in == null) {
                return;
            }
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(in, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    int sep = line.indexOf(':');
                    if (sep <= 0 || sep + 1 >= line.length()) {
                        continue;
                    }
                    char ch = line.charAt(0);
                    String[] pys = line.substring(sep + 1).split(",");
                    TABLE.put(ch, pys);
                }
            }
        } catch (Exception ignored) {
            // 读取失败时退化为不按拼音匹配
        }
    }

    private static String[] keysFor(String text) {
        String[] cached = CACHE.get(text);
        if (cached != null) {
            return cached;
        }
        ensureLoaded();
        // 每个状态存 [整拼, 首字母]
        List<String[]> states = new ArrayList<>();
        states.add(new String[]{"", ""});
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            String[] options;
            boolean ascii = (ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z') || (ch >= '0' && ch <= '9');
            if (ascii) {
                options = new String[]{String.valueOf(Character.toLowerCase(ch))};
            } else {
                String[] py = TABLE.get(ch);
                if (py == null) {
                    continue; // 标点/空格/表外字符：忽略
                }
                int n = Math.min(py.length, MAX_READINGS_PER_CHAR);
                options = new String[n];
                System.arraycopy(py, 0, options, 0, n);
            }
            List<String[]> next = new ArrayList<>(states.size() * options.length);
            outer:
            for (String[] st : states) {
                for (String opt : options) {
                    if (next.size() >= MAX_VARIANTS) {
                        break outer;
                    }
                    String full = st[0] + opt;
                    String initials = st[1] + (ascii ? opt : opt.substring(0, 1));
                    next.add(new String[]{full, initials});
                }
            }
            if (!next.isEmpty()) {
                states = next;
            }
        }
        LinkedHashSet<String> keys = new LinkedHashSet<>();
        for (String[] st : states) {
            if (!st[0].isEmpty()) {
                keys.add(st[0]);
            }
            if (!st[1].isEmpty()) {
                keys.add(st[1]);
            }
        }
        String[] result = keys.toArray(new String[0]);
        if (CACHE.size() > 8192) {
            CACHE.clear();
        }
        CACHE.put(text, result);
        return result;
    }

    /**
     * 文本的拼音（整拼或首字母，含多音字组合，可跨字截取）是否包含 query。
     * query 需已转小写并去掉空格。
     */
    public static boolean matches(String text, String query) {
        if (text == null || text.isEmpty() || query == null || query.isEmpty()) {
            return false;
        }
        // 纯中文查询（直接输入汉字）不走拼音
        for (String key : keysFor(text)) {
            if (key.contains(query)) {
                return true;
            }
        }
        return false;
    }
}
