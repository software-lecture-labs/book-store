package com.bookstore.app;

import com.bookstore.shared.kernel.task.BackgroundTasks;

import java.lang.System.Logger.Level;
import java.util.concurrent.Executor;

import javax.naming.InitialContext;
import javax.naming.NamingException;

/**
 * Hands background work to the container's managed executor (Jakarta Concurrency), whose threads
 * may start transactions. Where there is none, as in the CDI wiring test, the work runs at once.
 */
public final class ManagedBackgroundTasks implements BackgroundTasks {

    /** The container's default executor. */
    static final String EXECUTOR = "java:comp/DefaultManagedExecutorService";

    private static final System.Logger LOG = System.getLogger(ManagedBackgroundTasks.class.getName());

    @Override
    public void submit(Runnable task) {
        Executor executor;
        try {
            executor = InitialContext.doLookup(EXECUTOR);
        } catch (NamingException e) {
            LOG.log(Level.DEBUG, "No managed executor; running the task at once", e);
            task.run();
            return;
        }
        executor.execute(task);
    }
}
