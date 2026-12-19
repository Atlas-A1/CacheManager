package com.app.cachemanager;

import android.util.Log;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * One persistent root shell (KernelSU su) shared by the whole app.
 * Commands are queued and executed one at a time by a worker thread.
 */
final class RootShell {
    private static final String TAG = "RootShell";
    private static final RootShell INSTANCE = new RootShell();

    static RootShell get() {
        return INSTANCE;
    }

    interface LineCallback {
        void onLine(String line);
    }

    interface DoneCallback {
        void onDone(Result r);
    }

    static final class Result {
        final int exit;
        final boolean timedOut;
        final boolean unavailable;
        final String output;

        Result(int exit, boolean timedOut, boolean unavailable, String output) {
            this.exit = exit;
            this.timedOut = timedOut;
            this.unavailable = unavailable;
            this.output = output == null ? "" : output;
        }

        boolean ok() {
            return !timedOut && !unavailable && exit == 0;
        }
    }

    private static final class Cmd {
        final int id;
        final String script;
        final long timeoutMs;
        final LineCallback lineCb;
        final DoneCallback done;

        Cmd(int id, String script, long timeoutMs, LineCallback lineCb, DoneCallback done) {
            this.id = id;
            this.script = script;
            this.timeoutMs = timeoutMs;
            this.lineCb = lineCb;
            this.done = done;
        }
    }

    private static final String EOF = "\u0000__ROOTSHELL_EOF__";
    private static final int MAX_OUTPUT = 4 * 1024 * 1024;

    private Process proc;
    private BufferedWriter writer;
    private LinkedBlockingQueue<String> lines = new LinkedBlockingQueue<String>();
    private final LinkedBlockingQueue<Cmd> queue = new LinkedBlockingQueue<Cmd>();
    private final AtomicInteger seq = new AtomicInteger(0);
    private volatile boolean ready;
    private Thread workerThread;

    private RootShell() {
    }

    boolean isReady() {
        synchronized (this) {
            return ready && proc != null && proc.isAlive();
        }
    }

    private boolean startLocked() {
        if (ready && proc != null && proc.isAlive()) return true;
        cleanupLocked();
        try {
            File su = new File("/system/bin/su");
            String bin = su.exists() ? "/system/bin/su" : "su";
            ProcessBuilder pb = new ProcessBuilder(bin, "-M");
            pb.redirectErrorStream(true);
            final Process p = pb.start();
            proc = p;
            writer = new BufferedWriter(new OutputStreamWriter(p.getOutputStream(), StandardCharsets.UTF_8));
            final LinkedBlockingQueue<String> q = new LinkedBlockingQueue<String>();
            lines = q;
            ready = true;
            Thread reader = new Thread(new Runnable() {
                @Override
                public void run() {
                    try (BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                        String line;
                        while ((line = br.readLine()) != null) q.add(line);
                    } catch (Throwable ignored) {
                    }
                    q.add(EOF);
                }
            }, "rootshell-reader");
            reader.setDaemon(true);
            reader.start();
            if (workerThread == null || !workerThread.isAlive()) {
                workerThread = new Thread(new Runnable() {
                    @Override
                    public void run() {
                        workerLoop();
                    }
                }, "rootshell-worker");
                workerThread.setDaemon(true);
                workerThread.start();
            }
            return true;
        } catch (Throwable t) {
            Log.w(TAG, "start failed", t);
            cleanupLocked();
            return false;
        }
    }

    private void cleanupLocked() {
        ready = false;
        Process p = proc;
        proc = null;
        writer = null;
        if (p != null) {
            try {
                p.destroy();
            } catch (Throwable ignored) {
            }
        }
    }

    private void workerLoop() {
        while (true) {
            Cmd cmd;
            try {
                cmd = queue.take();
            } catch (InterruptedException e) {
                return;
            }
            Process p;
            BufferedWriter w;
            LinkedBlockingQueue<String> q;
            synchronized (this) {
                if (!(ready && proc != null && proc.isAlive())) startLocked();
                p = proc;
                w = writer;
                q = lines;
            }
            if (p == null || w == null) {
                safeDone(cmd, new Result(-1, false, true, "su unavailable"));
                continue;
            }
            int id = cmd.id;
            StringBuilder out = new StringBuilder();
            long deadline = System.currentTimeMillis() + Math.max(1000L, cmd.timeoutMs);
            try {
                w.write("{ " + cmd.script + "\n} 2>&1; echo \"@@DONE_" + id + "_$?@@\"\n");
                w.flush();
            } catch (Throwable t) {
                synchronized (this) {
                    cleanupLocked();
                }
                safeDone(cmd, new Result(-1, false, true, "write failed"));
                continue;
            }
            boolean finished = false;
            int exit = -1;
            boolean timedOut = false;
            boolean eof = false;
            final String prefix = "@@DONE_" + id + "_";
            while (true) {
                long remain = deadline - System.currentTimeMillis();
                if (remain <= 0) {
                    timedOut = true;
                    break;
                }
                String line;
                try {
                    line = q.poll(Math.min(remain, 500), TimeUnit.MILLISECONDS);
                } catch (InterruptedException e) {
                    timedOut = true;
                    break;
                }
                if (line == null) continue;
                if (line == EOF) {
                    eof = true;
                    break;
                }
                if (line.startsWith(prefix) && line.endsWith("@@")) {
                    String num = line.substring(prefix.length(), line.length() - 2).trim();
                    try {
                        exit = Integer.parseInt(num);
                    } catch (Throwable ignored) {
                    }
                    finished = true;
                    break;
                }
                if (cmd.lineCb != null) {
                    try {
                        cmd.lineCb.onLine(line);
                    } catch (Throwable ignored) {
                    }
                }
                if (out.length() < MAX_OUTPUT) out.append(line).append('\n');
            }
            if (!finished) {
                synchronized (this) {
                    cleanupLocked();
                }
            }
            boolean unavailable = eof || (!finished && !timedOut);
            safeDone(cmd, new Result(exit, timedOut, unavailable, out.toString()));
        }
    }

    private void safeDone(Cmd cmd, Result r) {
        try {
            if (cmd.done != null) cmd.done.onDone(r);
        } catch (Throwable ignored) {
        }
    }

    void submit(String script, long timeoutMs, LineCallback lineCb, DoneCallback doneCb) {
        Cmd c = new Cmd(seq.incrementAndGet(), script, timeoutMs, lineCb, doneCb);
        boolean started;
        synchronized (this) {
            started = startLocked();
        }
        if (!started) {
            safeDone(c, new Result(-1, false, true, "su unavailable"));
            return;
        }
        queue.add(c);
    }

    Result runSync(String script, long timeoutMs) {
        final Result[] box = new Result[1];
        final CountDownLatch latch = new CountDownLatch(1);
        submit(script, timeoutMs, null, new DoneCallback() {
            @Override
            public void onDone(Result r) {
                box[0] = r;
                latch.countDown();
            }
        });
        try {
            if (!latch.await(timeoutMs + 8000L, TimeUnit.MILLISECONDS)) {
                return new Result(-1, true, false, "wait timeout");
            }
        } catch (InterruptedException e) {
            return new Result(-1, true, false, "interrupted");
        }
        return box[0] != null ? box[0] : new Result(-1, false, true, "no result");
    }
}
