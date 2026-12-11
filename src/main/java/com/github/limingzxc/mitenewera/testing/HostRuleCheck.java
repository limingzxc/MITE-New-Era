package com.github.limingzxc.mitenewera.testing;

/** A check which exercises an explicitly enabled, live Forge host fixture. */
public interface HostRuleCheck {

    /** Stable identifier used in logs and acceptance records. */
    String id();

    /** Run on the server command thread. Throw an exception or assertion on failure. */
    void verify(HostTestContext context) throws Exception;
}
