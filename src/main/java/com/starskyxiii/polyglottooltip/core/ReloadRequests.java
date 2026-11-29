package com.starskyxiii.polyglottooltip.core;

public final class ReloadRequests {
    private long latest;

    public synchronized long begin() {
        return ++latest;
    }

    public synchronized void apply(long request, Runnable publish) {
        if (request == latest) {
            publish.run();
        }
    }
}
