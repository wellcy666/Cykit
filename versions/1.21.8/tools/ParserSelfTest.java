import com.cykit.FinderParse;
import com.cykit.FinderParse.Kind;
import com.cykit.HighlightStore;
import com.cykit.HighlightTarget;

/**
 * 纯 Java 自测：不启动游戏，直接校验解析器与仓库逻辑。
 * 编译：javac -encoding UTF-8 -d out src/main/java/com/cykit/FinderParse.java \
 *        src/main/java/com/cykit/HighlightTarget.java src/main/java/com/cykit/HighlightStore.java \
 *        tools/ParserSelfTest.java
 * 运行：java -cp out ParserSelfTest
 */
public final class ParserSelfTest {

    private static int failed = 0;
    private static int passed = 0;

    public static void main(String[] args) {
        // ---------- 结果行 ----------
        check("en_item", "Found 64 items in container Chest at [123, 64, -45]",
                Kind.CONTAINER, "Chest", "64 items", 123, 64, -45);
        check("en_item_H", "Found 64 items in container Chest at [123, 64, -45] [H]",
                Kind.CONTAINER, "Chest", "64 items", 123, 64, -45);
        check("en_item_custom_name", "Found 2 stacks 12 items in container 钻石仓库 at [-8, 70, 1337]",
                Kind.CONTAINER, "钻石仓库", "2 stacks 12 items", -8, 70, 1337);
        check("zh_item", "在位于[123, 64, -45]的箱子中找到了64个",
                Kind.CONTAINER, "箱子", "64个", 123, 64, -45);
        check("zh_item_name", "在位于[-8, 70, 1337]的钻石仓库中找到了2组12个",
                Kind.CONTAINER, "钻石仓库", "2组12个", -8, 70, 1337);
        // ---- 1.21.8 实机抓到的真实输出（v1.41.6，句式是「找到」而不是「找到了」，[H] 在坐标后）----
        check("real_1218_h", "在位于[-36, 64, 19] [H]的箱子中找到3个",
                Kind.CONTAINER, "箱子", "3个", -36, 64, 19);
        check("real_1218_plain", "在位于[120, 70, -33]的木桶中找到64个",
                Kind.CONTAINER, "木桶", "64个", 120, 70, -33);
        check("en_block", "Found 3 Stone at [10, 5, -3]",
                Kind.BLOCK, "Stone", "3", 10, 5, -3);
        check("zh_block", "在[10, 5, -3]找到了3个石头",
                Kind.BLOCK, "石头", "3个", 10, 5, -3);
        check("en_trade", "Trade 1 of Villager at [5, 70, 9] sells it",
                Kind.TRADE, "Villager", "1", 5, 70, 9);
        check("zh_trade", "位于[5, 70, 9]的村民的第3项交易出售该物品",
                Kind.TRADE, "村民", "3", 5, 70, 9);
        check("zh_trade_book", "位于[5, 70, 9]的图书管理员的第1项交易出售经验修补附魔书",
                Kind.TRADE, "图书管理员", "1", 5, 70, 9);
        check("colored", "§aFound§r 64 items in container Chest at [1, 2, 3]",
                Kind.CONTAINER, "Chest", "64 items", 1, 2, 3);

        // ---------- 非结果行 ----------
        expectNull("not_result_cannot_find", "Could not find diamond in nearby containers");
        expectNull("not_result_zh_cannot_find", "在周围的容器中找不到钻石");
        expectNull("not_result_tp", "Teleported to [1, 2, 3]");
        expectNull("not_result_distance", "Distance from [0, 0, 0] to [10, 0, 10]: 14.142");
        expectNull("not_result_village", "最近的村庄位于 [123, 64, -456]");
        expectNull("not_result_sell", "出售 [1, 2, 3] 的物品");
        expectNull("not_result_found_garbage", "Found [1, 2, 3] something");
        check("zh_item_li", "在位于[1, 2, 3]的箱子里找到了64个钻石",
                Kind.CONTAINER, "箱子", "64个钻石", 1, 2, 3);

        // ---------- 新一轮查找标志 ----------
        expectNewRun("head_en", "Found 12 stacks of Diamond in 5 nearby containers", true);
        expectNewRun("head_zh", "在周围5个容器中找到了12个钻石", true);
        expectNewRun("head_zh_real", "在周围1个容器中找到3个鞘翅", true);
        expectNewRun("real_each_not_head", "在位于[-36, 64, 19] [H]的箱子中找到3个", false);
        expectNewRun("progress_en", "Searching nearby containers for Diamond: 37%", true);
        expectNewRun("progress_zh", "正在从周围容器中查找钻石：37%", true);
        expectNewRun("result_is_not_head", "Found 64 items in container Chest at [1, 2, 3]", false);
        expectNewRun("random_cannot_find", "我找不到路了", false);

        // ---------- 仓库：去重 / 续期 / 过期 / 上限 ----------
        HighlightStore store = new HighlightStore();
        store.setDefaultDurationMs(1000L);
        long t0 = 100_000L;
        boolean a = store.add(1, 2, 3, "minecraft:overworld", "Chest", "64", Kind.CONTAINER, false, t0);
        boolean b = store.add(1, 2, 3, "minecraft:overworld", "Chest", "64", Kind.CONTAINER, false, t0 + 500);
        boolean c = store.add(1, 2, 3, "minecraft:nether", "Chest", "64", Kind.CONTAINER, false, t0);
        assertEquals("store_new_first", true, a);
        assertEquals("store_dup_second", false, b);
        assertEquals("store_other_dim_new", true, c);
        assertEquals("store_size", 2, store.size());
        store.prune(t0 + 1200);
        assertEquals("store_prune_first", 1, store.size());
        store.reset();
        assertEquals("store_reset", 0, store.size());

        HighlightStore capped = new HighlightStore();
        capped.setMaxTargets(2);
        capped.add(0, 0, 0, "d", "a", null, Kind.BLOCK, false, t0);
        capped.add(1, 0, 0, "d", "b", null, Kind.BLOCK, false, t0);
        capped.add(2, 0, 0, "d", "c", null, Kind.BLOCK, false, t0);
        assertEquals("store_cap", 2, capped.size());
        HighlightTarget first = capped.snapshot().get(0);
        assertEquals("store_cap_fifo", 1, first.x);

        System.out.println();
        System.out.println("========================================");
        System.out.printf("passed=%d failed=%d%n", passed, failed);
        System.out.println("========================================");
        if (failed > 0) {
            System.exit(1);
        }
    }

    private static void check(String name, String line, Kind kind, String label, String count,
                              int x, int y, int z) {
        FinderParse.Parsed p = FinderParse.parse(line);
        if (p == null) {
            fail(name, "解析结果为空，期望 " + x + "," + y + "," + z + " " + label);
            return;
        }
        boolean ok = p.kind() == kind && p.x() == x && p.y() == y && p.z() == z
                && eq(p.label(), label) && (count == null ? p.count() == null : eq(p.count(), count));
        if (ok) {
            passed++;
            System.out.printf("  OK   %-22s -> %s%n", name, p);
        } else {
            fail(name, String.format("%s 期望 kind=%s label=%s count=%s pos=[%d,%d,%d]",
                    p, kind, label, count, x, y, z));
        }
    }

    private static void expectNull(String name, String line) {
        FinderParse.Parsed p = FinderParse.parse(line);
        if (p == null) {
            passed++;
            System.out.printf("  OK   %-22s -> null%n", name);
        } else {
            fail(name, "本应忽略却解析出 " + p);
        }
    }

    private static void expectNewRun(String name, String line, boolean expected) {
        boolean actual = FinderParse.isNewRun(line);
        if (actual == expected) {
            passed++;
            System.out.printf("  OK   %-22s -> newRun=%s%n", name, actual);
        } else {
            fail(name, "newRun=" + actual + " 期望 " + expected);
        }
    }

    private static void assertEquals(String name, Object expected, Object actual) {
        if (expected == null ? actual == null : expected.equals(actual)) {
            passed++;
            System.out.printf("  OK   %-22s -> %s%n", name, actual);
        } else {
            fail(name, "实际 " + actual + " 期望 " + expected);
        }
    }

    private static boolean eq(String a, String b) {
        return a == null ? b == null : a.equals(b);
    }

    private static void fail(String name, String msg) {
        failed++;
        System.out.printf("  FAIL %-22s %s%n", name, msg);
    }
}
