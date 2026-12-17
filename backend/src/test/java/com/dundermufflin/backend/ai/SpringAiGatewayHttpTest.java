package com.dundermufflin.backend.ai;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Real Spring AI client against a local fake Chat Completions server; no real key or spend. */
class SpringAiGatewayHttpTest {
    @Test void sendsChatCompletionThroughSpringAiAndExtractsAnswer() throws Exception {
        var path=new AtomicReference<String>();
        var method=new AtomicReference<String>();
        var authorization=new AtomicReference<String>();
        var body=new AtomicReference<String>();
        HttpServer server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/", exchange -> {
            try {
                path.set(exchange.getRequestURI().getPath());
                method.set(exchange.getRequestMethod());
                authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
                body.set(new String(exchange.getRequestBody().readAllBytes(),StandardCharsets.UTF_8));
                byte[] reply="""
                    {"id":"chatcmpl-test","object":"chat.completion","created":1700000000,
                    "model":"test-model","choices":[{"index":0,"message":{"role":"assistant",
                    "content":"Review stock levels."},"finish_reason":"stop","logprobs":null}],
                    "usage":{"prompt_tokens":20,"completion_tokens":4,"total_tokens":24}}
                    """.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type","application/json");
                exchange.sendResponseHeaders(200,reply.length);
                exchange.getResponseBody().write(reply);
            } finally { exchange.close(); }
        });
        server.start();
        try {
            var gateway=new SpringAiGateway("fake-local-key","http://127.0.0.1:"+server.getAddress().getPort()+"/v1","test-model");
            assertTrue(gateway.ready());
            assertEquals("Review stock levels.",gateway.answer("Read-only instructions","Stock context"));
            assertEquals("/v1/chat/completions",path.get());
            assertEquals("POST",method.get());
            assertEquals("Bearer fake-local-key",authorization.get());
            assertTrue(body.get().contains("Read-only instructions"));
            assertTrue(body.get().contains("Stock context"));
            assertTrue(body.get().contains("test-model"));
            assertTrue(body.get().contains("\"max_completion_tokens\":800") || body.get().contains("\"max_completion_tokens\": 800"));
            assertFalse(body.get().contains("fake-local-key"));
        } finally { server.stop(0); }
    }
}
