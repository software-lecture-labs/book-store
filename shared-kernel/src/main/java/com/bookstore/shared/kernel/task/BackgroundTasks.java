package com.bookstore.shared.kernel.task;

/**
 * Runs work apart from the request that asked for it, so the answer does not wait for it and does
 * not take longer or shorter depending on what the work finds. On the server the container's managed
 * executor runs it; tests and the hand-written composition root run it at once with {@link #inline()}.
 */
@FunctionalInterface
public interface BackgroundTasks {

    /**
     * Hands work off. It must catch and log its own failures: nobody waits for it.
     *
     * @param task the work
     */
    void submit(Runnable task);

    /** @return background tasks that run the work at once, in the caller's thread */
    static BackgroundTasks inline() {
        return Runnable::run;
    }
}
