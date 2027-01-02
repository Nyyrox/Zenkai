package kotlinx.coroutines;

import kotlin.coroutines.Continuation;
import kotlin.coroutines.CoroutineContext;
import kotlin.jvm.functions.Function2;

/**
 * Compatibility shim for CloudStream `.cs3` plugins compiled against builds that emit
 * `kotlinx.coroutines.BuildersKt.runBlockingK(CoroutineContext, Function2)`.
 * CloudStreamCs3Runtime rewrites `Lkotlinx/coroutines/BuildersKt;` -> `Lkotlinx/coroutines/BuildersK2;`
 * in-place (identical 31-byte descriptor) when `runBlockingK` is present in a plugin DEX.
 */
public final class BuildersK2 {
    private BuildersK2() {}

    public static <T> T runBlockingK(
        CoroutineContext context,
        Function2<? super CoroutineScope, ? super Continuation<? super T>, ? extends Object> block
    ) throws InterruptedException {
        return BuildersKt.runBlocking(context, block);
    }

    public static <T> T runBlocking(
        CoroutineContext context,
        Function2<? super CoroutineScope, ? super Continuation<? super T>, ? extends Object> block
    ) throws InterruptedException {
        return BuildersKt.runBlocking(context, block);
    }

    public static <T> Object withContext(
        CoroutineContext context,
        Function2<? super CoroutineScope, ? super Continuation<? super T>, ? extends Object> block,
        Continuation<? super T> continuation
    ) {
        return BuildersKt.withContext(context, block, continuation);
    }

    public static Job launch(
        CoroutineScope scope,
        CoroutineContext context,
        CoroutineStart start,
        Function2<? super CoroutineScope, ? super Continuation<? super kotlin.Unit>, ? extends Object> block
    ) {
        return BuildersKt.launch(scope, context, start, block);
    }

    public static Job launch$default(
        CoroutineScope scope,
        CoroutineContext context,
        CoroutineStart start,
        Function2<? super CoroutineScope, ? super Continuation<? super kotlin.Unit>, ? extends Object> block,
        int mask,
        Object handler
    ) {
        CoroutineContext ctx = ((mask & 1) != 0) ? kotlin.coroutines.EmptyCoroutineContext.INSTANCE : context;
        CoroutineStart st = ((mask & 2) != 0) ? CoroutineStart.DEFAULT : start;
        return BuildersKt.launch(scope, ctx, st, block);
    }

    public static <T> Deferred<T> async(
        CoroutineScope scope,
        CoroutineContext context,
        CoroutineStart start,
        Function2<? super CoroutineScope, ? super Continuation<? super T>, ? extends Object> block
    ) {
        return BuildersKt.async(scope, context, start, block);
    }

    public static <T> Deferred<T> async$default(
        CoroutineScope scope,
        CoroutineContext context,
        CoroutineStart start,
        Function2<? super CoroutineScope, ? super Continuation<? super T>, ? extends Object> block,
        int mask,
        Object handler
    ) {
        CoroutineContext ctx = ((mask & 1) != 0) ? kotlin.coroutines.EmptyCoroutineContext.INSTANCE : context;
        CoroutineStart st = ((mask & 2) != 0) ? CoroutineStart.DEFAULT : start;
        return BuildersKt.async(scope, ctx, st, block);
    }

    public static <T> T runBlocking$default(
        CoroutineContext context,
        Function2<? super CoroutineScope, ? super Continuation<? super T>, ? extends Object> block,
        int mask,
        Object handler
    ) throws InterruptedException {
        CoroutineContext ctx = ((mask & 1) != 0) ? kotlin.coroutines.EmptyCoroutineContext.INSTANCE : context;
        return BuildersKt.runBlocking(ctx, block);
    }
}
