package kotlinx.coroutines;

import kotlin.Unit;
import kotlin.coroutines.Continuation;
import kotlin.coroutines.CoroutineContext;
import kotlin.coroutines.EmptyCoroutineContext;
import kotlin.jvm.functions.Function2;

public final class BuildersKt {
    public static final <T> T runBlocking(
            CoroutineContext context,
            Function2<? super CoroutineScope, ? super Continuation<? super T>, ? extends Object> block
    ) throws InterruptedException {
        return BuildersKt__BuildersKt.runBlocking(context, block);
    }

    @SuppressWarnings("unchecked")
    public static Object runBlocking$default(
            CoroutineContext context,
            Function2 block,
            int mask,
            Object handler
    ) throws InterruptedException {
        CoroutineContext ctx = ((mask & 1) != 0 || context == null) ? EmptyCoroutineContext.INSTANCE : context;
        return BuildersKt__BuildersKt.runBlocking(ctx, block);
    }

    @SuppressWarnings("unchecked")
    public static final <T> T runBlockingK(
            CoroutineContext context,
            Function2<? super CoroutineScope, ? super Continuation<? super T>, ? extends Object> block
    ) throws InterruptedException {
        CoroutineContext ctx = context != null ? context : EmptyCoroutineContext.INSTANCE;
        return BuildersKt__BuildersKt.runBlocking(ctx, block);
    }

    @SuppressWarnings("unchecked")
    public static Object runBlockingK$default(
            CoroutineContext context,
            Function2 block,
            int mask,
            Object handler
    ) throws InterruptedException {
        CoroutineContext ctx = ((mask & 1) != 0 || context == null) ? EmptyCoroutineContext.INSTANCE : context;
        return BuildersKt__BuildersKt.runBlocking(ctx, block);
    }

    public static final Job launch(
            CoroutineScope scope,
            CoroutineContext context,
            CoroutineStart start,
            Function2<? super CoroutineScope, ? super Continuation<? super Unit>, ? extends Object> block
    ) {
        return BuildersKt__Builders_commonKt.launch(scope, context, start, block);
    }

    @SuppressWarnings("unchecked")
    public static Job launch$default(
            CoroutineScope scope,
            CoroutineContext context,
            CoroutineStart start,
            Function2 block,
            int mask,
            Object handler
    ) {
        CoroutineContext ctx = ((mask & 1) != 0 || context == null) ? EmptyCoroutineContext.INSTANCE : context;
        CoroutineStart st = ((mask & 2) != 0 || start == null) ? CoroutineStart.DEFAULT : start;
        return BuildersKt__Builders_commonKt.launch(scope, ctx, st, block);
    }

    public static final <T> Deferred<T> async(
            CoroutineScope scope,
            CoroutineContext context,
            CoroutineStart start,
            Function2<? super CoroutineScope, ? super Continuation<? super T>, ? extends Object> block
    ) {
        return BuildersKt__Builders_commonKt.async(scope, context, start, block);
    }

    @SuppressWarnings("unchecked")
    public static Deferred async$default(
            CoroutineScope scope,
            CoroutineContext context,
            CoroutineStart start,
            Function2 block,
            int mask,
            Object handler
    ) {
        CoroutineContext ctx = ((mask & 1) != 0 || context == null) ? EmptyCoroutineContext.INSTANCE : context;
        CoroutineStart st = ((mask & 2) != 0 || start == null) ? CoroutineStart.DEFAULT : start;
        return BuildersKt__Builders_commonKt.async(scope, ctx, st, block);
    }

    public static final <T> Object withContext(
            CoroutineContext context,
            Function2<? super CoroutineScope, ? super Continuation<? super T>, ? extends Object> block,
            Continuation<? super T> completion
    ) {
        return BuildersKt__Builders_commonKt.withContext(context, block, completion);
    }

    public static final <T> Object invoke(
            CoroutineDispatcher dispatcher,
            Function2<? super CoroutineScope, ? super Continuation<? super T>, ? extends Object> block,
            Continuation<? super T> completion
    ) {
        return BuildersKt__Builders_commonKt.invoke(dispatcher, block, completion);
    }
}
