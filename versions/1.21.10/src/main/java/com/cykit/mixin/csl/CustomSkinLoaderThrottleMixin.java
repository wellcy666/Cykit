package com.cykit.mixin.csl;

import com.cykit.CykitValues;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * CustomSkinLoader 限流（可选联动，装了 CustomSkinLoader 才生效）。
 *
 * <p>CustomSkinLoader 15.x 的 {@code ThreadPoolFactory} 在 Java 21+ 走 MR-JAR 版本，
 * 直接返回 {@code Executors.newVirtualThreadPerTaskExecutor()}。服务器上有几百个假人时，
 * 它会给每个玩家、每个皮肤站各开一个虚拟线程并发查皮肤：几百上千个线程挤在
 * {@code MojangAPILoader.loadGameProfileCached} 的 {@code ConcurrentHashMap.computeIfAbsent}
 * 里反复争锁（HTTP 在锁里做），实测能把 8 个核持续吃满。
 *
 * <p>开启 cslThrottle（默认关）后，把 CSL 的两个线程池（THREAD_POOL / PROFILE_THREAD_POOL）
 * 换成固定 2 线程的 ThreadPoolExecutor；队列顺序沿用 CSL 原逻辑（fifo=true 先进先出，
 * fifo=false 后进先出）。皮肤功能保留，只是排队慢慢加载，不再并发爆炸。
 */
@Mixin(targets = "customskinloader.utils.ThreadPoolFactory", remap = false)
public abstract class CustomSkinLoaderThrottleMixin {

    /** 每个池最多几个线程（两个池合计最多 4 个）。 */
    @Unique
    private static final int CYKIT_MAX_THREADS = 2;

    @Unique
    private static final AtomicInteger CYKIT_THREAD_ID = new AtomicInteger();

    @Inject(method = "create", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void cykit$throttlePools(int size, boolean fifo, CallbackInfoReturnable<ExecutorService> cir) {
        if (!CykitValues.cslThrottle()) {
            return;
        }
        int n = Math.max(1, Math.min(size, CYKIT_MAX_THREADS));
        ThreadFactory factory = r -> {
            Thread t = new Thread(r, "Cykit-CSL-" + CYKIT_THREAD_ID.incrementAndGet());
            t.setDaemon(true);
            return t;
        };
        BlockingQueue<Runnable> queue = fifo ? new LinkedBlockingDeque<>() : new LifoQueue();
        ThreadPoolExecutor pool = new ThreadPoolExecutor(n, n, 60L, TimeUnit.SECONDS, queue, factory);
        pool.allowCoreThreadTimeOut(true);
        cir.setReturnValue(pool);
    }

    /** 与 CSL 原来的 LIFO 队列同义：offer 进队尾，poll/take 从队尾取（后进先出）。 */
    @Unique
    private static final class LifoQueue extends LinkedBlockingDeque<Runnable> {
        @Override
        public Runnable poll() {
            return this.pollLast();
        }

        @Override
        public Runnable take() throws InterruptedException {
            return this.takeLast();
        }

        @Override
        public Runnable poll(long timeout, TimeUnit unit) throws InterruptedException {
            return this.pollLast(timeout, unit);
        }
    }
}
