package ua.danyazero.obsession.api.action;

import ua.danyazero.obsession.api.elements.AssertException;

public final class HandlerStatus {

    private static final String COMPILED = "Status functions are compiled, never executed";

    private HandlerStatus() { }

    public static boolean isPending(BrowserHandler handler) {
        throw new AssertException(COMPILED);
    }

    public static <A> boolean isPending(UnaryHandler<A> handler) {
        throw new AssertException(COMPILED);
    }

    public static <A, B> boolean isPending(BiServerHandler<A, B> handler) {
        throw new AssertException(COMPILED);
    }

    public static <A, B, C> boolean isPending(TriServerHandler<A, B, C> handler) {
        throw new AssertException(COMPILED);
    }

    public static boolean isPending(CallStatus call) {
        throw new AssertException(COMPILED);
    }

    public static String errorOf(BrowserHandler handler) {
        throw new AssertException(COMPILED);
    }

    public static <A> String errorOf(UnaryHandler<A> handler) {
        throw new AssertException(COMPILED);
    }

    public static <A, B> String errorOf(BiServerHandler<A, B> handler) {
        throw new AssertException(COMPILED);
    }

    public static <A, B, C> String errorOf(TriServerHandler<A, B, C> handler) {
        throw new AssertException(COMPILED);
    }

    public static String errorOf(CallStatus call) {
        throw new AssertException(COMPILED);
    }

    public static boolean isFailed(BrowserHandler handler) {
        throw new AssertException(COMPILED);
    }

    public static <A> boolean isFailed(UnaryHandler<A> handler) {
        throw new AssertException(COMPILED);
    }

    public static <A, B> boolean isFailed(BiServerHandler<A, B> handler) {
        throw new AssertException(COMPILED);
    }

    public static <A, B, C> boolean isFailed(TriServerHandler<A, B, C> handler) {
        throw new AssertException(COMPILED);
    }

    public static boolean isFailed(CallStatus call) {
        throw new AssertException(COMPILED);
    }

    public static boolean failedWith(BrowserHandler handler, Class<? extends Throwable> type) {
        throw new AssertException(COMPILED);
    }

    public static <A> boolean failedWith(UnaryHandler<A> handler, Class<? extends Throwable> type) {
        throw new AssertException(COMPILED);
    }

    public static <A, B> boolean failedWith(BiServerHandler<A, B> handler, Class<? extends Throwable> type) {
        throw new AssertException(COMPILED);
    }

    public static <A, B, C> boolean failedWith(TriServerHandler<A, B, C> handler, Class<? extends Throwable> type) {
        throw new AssertException(COMPILED);
    }

    public static boolean failedWith(CallStatus call, Class<? extends Throwable> type) {
        throw new AssertException(COMPILED);
    }

    public static void clearError(BrowserHandler handler) {
        throw new AssertException(COMPILED);
    }

    public static <A> void clearError(UnaryHandler<A> handler) {
        throw new AssertException(COMPILED);
    }

    public static <A, B> void clearError(BiServerHandler<A, B> handler) {
        throw new AssertException(COMPILED);
    }

    public static <A, B, C> void clearError(TriServerHandler<A, B, C> handler) {
        throw new AssertException(COMPILED);
    }

    public static void clearError(CallStatus call) {
        throw new AssertException(COMPILED);
    }

    public static <D, E extends Throwable & ErrorDetails<D>> D detailsOf(BrowserHandler handler, Class<E> type) {
        throw new AssertException(COMPILED);
    }

    public static <A, D, E extends Throwable & ErrorDetails<D>> D detailsOf(UnaryHandler<A> handler, Class<E> type) {
        throw new AssertException(COMPILED);
    }

    public static <A, B, D, E extends Throwable & ErrorDetails<D>> D detailsOf(BiServerHandler<A, B> handler, Class<E> type) {
        throw new AssertException(COMPILED);
    }

    public static <A, B, C, D, E extends Throwable & ErrorDetails<D>> D detailsOf(TriServerHandler<A, B, C> handler, Class<E> type) {
        throw new AssertException(COMPILED);
    }

    public static <D, E extends Throwable & ErrorDetails<D>> D detailsOf(CallStatus call, Class<E> type) {
        throw new AssertException(COMPILED);
    }
}
