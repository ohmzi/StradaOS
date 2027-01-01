package com.stradaos.launcher;

import java.net.*;

/** What the driver reads when the internet fails, and when StradaOS tries again by itself. */
public class NetFailTest {
    static void ok(boolean b, String what) { if (!b) throw new AssertionError(what); System.out.println("ok  " + what); }

    static int runs;
    static int insist(final int... answers) {
        runs = 0;
        return NetFail.insist(new NetFail.Try() { public int run() { return answers[Math.min(runs++, answers.length - 1)]; } }, new long[]{1, 1}, 5000);
    }

    public static void main(String[] a) {
        ok(NetFail.kind(new ConnectException("failed to connect")) == NetFail.DOWN, "refused or unreachable: no connection");
        ok(NetFail.kind(new NoRouteToHostException()) == NetFail.DOWN, "no route to the server: no connection");
        ok(NetFail.kind(new javax.net.ssl.SSLHandshakeException("connection closed")) == NetFail.DOWN, "cut during the secure greeting: no connection");
        ok(NetFail.kind(new UnknownHostException("x")) == NetFail.NO_NET, "name not found: no internet");
        ok(NetFail.kind(new SocketTimeoutException()) == NetFail.SLOW, "timeout: slow");
        ok(NetFail.kind(new Exception("HTTP 503")) == NetFail.BUSY && NetFail.kind(new Exception("HTTP 429")) == NetFail.BUSY, "server error: busy");
        ok(NetFail.kind(new Exception("HTTP 400")) == NetFail.NO, "400: no route there");
        ok(NetFail.kind(new RuntimeException(new ConnectException())) == NetFail.DOWN, "the cause counts");

        ok(NetFail.known(NetFail.BUSY, NetFail.DOWN) == NetFail.BUSY, "the server that answered is the one reported");
        ok(!NetFail.offline(NetFail.BUSY) && !NetFail.offline(NetFail.NO), "a server that answers with an error is not being offline");

        for (int k = NetFail.NONE; k <= NetFail.NO; k++) for (String s : new String[]{NetFail.route(k), NetFail.search(k)})
            ok(s.indexOf(' ') > 0 && !s.contains("Exception") && !s.contains("HTTP"), "plain words: " + s);

        ok(insist(NetFail.DOWN, NetFail.NONE) == NetFail.NONE && runs == 2, "a short cut is retried and works");
        ok(insist(NetFail.DOWN) == NetFail.DOWN && runs == 3, "gives up after three tries");
        ok(insist(NetFail.BUSY) == NetFail.BUSY && runs == 1, "a busy server is not asked again at once");
        ok(insist(NetFail.NO) == NetFail.NO && runs == 1, "no route: no second try");
        runs = 0;
        NetFail.insist(new NetFail.Try() { public int run() { runs++; return NetFail.SLOW; } }, new long[]{50, 50}, 20);
        ok(runs == 1, "no retry once the time is used up");
    }
}
