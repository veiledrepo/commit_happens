package com.dundermufflin.backend;

import org.springframework.test.context.DynamicPropertyRegistry;
import java.util.regex.Pattern;

/** Never allow integration-test migrations to target the team's real database. */
final class IsolatedTestDatabase {
    private static final Pattern ALLOWED = Pattern.compile(
        "jdbc:postgresql://(?:localhost|127\\.0\\.0\\.1):[0-9]{1,5}/commit_happens_test(?:_[A-Za-z0-9]+)?");

    private IsolatedTestDatabase() {}
    static void configure(DynamicPropertyRegistry properties) {
        String url = System.getenv("TEST_DB_URL");
        if (url == null || !ALLOWED.matcher(url).matches())
            throw new IllegalStateException("Use a disposable loopback PostgreSQL database named commit_happens_test (or commit_happens_test_suffix)");
        String user = System.getenv("TEST_DB_USER");
        if (user == null || user.isBlank()) throw new IllegalStateException("TEST_DB_USER is required");
        String password = System.getenv().getOrDefault("TEST_DB_PASSWORD", "");
        properties.add("spring.datasource.url", () -> url);
        properties.add("spring.datasource.username", () -> user);
        properties.add("spring.datasource.password", () -> password);
        properties.add("spring.liquibase.enabled", () -> true);
        properties.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        properties.add("app.ai.enabled", () -> false);
        properties.add("app.monitoring.enabled", () -> false);
        properties.add("app.routing.osrm-enabled", () -> false);
        properties.add("app.routing.tomtom-key", () -> "");
        properties.add("app.demo.auto-move", () -> false);
        properties.add("app.warehouse.name", () -> "Bengaluru Warehouse");
        properties.add("app.supplier.name", () -> "Demo Paper Supplier");
        properties.add("app.demo.product-sku", () -> "PAP-A4-001");
        properties.add("app.demo.quantity", () -> 1);
        properties.add("app.cors.origins", () -> "http://localhost:5173");
    }
}
