package com.dundermufflin.backend.ai;

/** Provider boundary. Only text is exchanged; no tools, repositories or mutations. */
public interface AiGateway {
    boolean ready();
    String answer(String system, String user);
}
