package com.example.leave.service;

/**
 * Stand-in for a service in aspect tests. It lives in the service package, so the aspects' pointcuts
 * match it exactly as they match the real services.
 */
public class SampleService {

    /**
     * @param name any text
     * @return a greeting containing it
     */
    public String greet(String name) {
        return "Hello " + name;
    }

    /** Always fails. */
    public void fail() {
        throw new IllegalStateException("boom");
    }
}
