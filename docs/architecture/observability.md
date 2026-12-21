# Observability Enhancements

## Distributed Tracing

### Configuration
```yaml
management:
  tracing:
    sampling:
      probability: 1.0  # 100% sampling (adjust for production)
  zipkin:
    tracing:
      endpoint: ${ZIPKIN_URL:http://localhost:9411/api/v2/spans}
```

### Trace Context Propagation
- **Outbox → RabbitMQ**: Trace headers injected via `MessageConverter`
- **RabbitMQ → Consumer**: Trace headers extracted, new span created as child
- **STOMP/WebSocket**: Trace context propagated via STOMP headers

### Dependencies
```kotlin
implementation("io.micrometer:micrometer-tracing-bridge-brave")
implementation("io.zipkin.reporter2:zipkin-reporter-brave")
```

---

## Metrics

### Domain-Level Metrics (Per Module)

| Metric | Type | Description | Labels |
|--------|------|-------------|--------|
| `domain.user.follow.total` | Counter | Total follow operations | result=success\|error |
| `domain.user.unfollow.total` | Counter | Total unfollow operations | result=success\|error |
| `domain.user.follow.duration` | Timer | Follow operation latency | - |
| `domain.user.privacy.change.total` | Counter | Total privacy setting changes | result=success\|error |
| `domain.post.create.duration` | Timer | Post creation latency | - |
| `domain.message.send.duration` | Timer | Message send latency | - |
| `domain.notification.created` | Counter | Notifications created | type=FOLLOW_REQUEST\|POST_REACTION\|... |
| `domain.outbox.publish.duration` | Timer | Outbox poller publish latency | - |
| `quietspace.outbox.events` | Counter | Domain events successfully published from the transactional outbox (Prometheus: `quietspace_outbox_events_total`) | eventType=UserRegistered\|UserFollowed\|UserUnfollowed\|UserPrivacyChanged\|PostCreated\|CommentCreated\|ReactionAdded\|MessageSent\|... |
| `domain.event.processing.duration` | Timer | Event consumer processing time | eventType=UserRegistered\|UserFollowed\|UserUnfollowed\|UserPrivacyChanged\|PostCreated\|CommentCreated\|ReactionAdded\|MessageSent |
| `domain.post.visibility.projector.duration` | Timer | PostVisibilityProjector event handling latency | eventType=UserRegistered\|UserPrivacyChanged\|UserFollowed\|UserUnfollowed |
| `domain.post.visibility.table.size` | Gauge | Rows in post_author_visibility table | - |
| `domain.post.viewer_author_access.size` | Gauge | Rows in viewer_author_access table | - |

### Standard JVM/HTTP Metrics (Auto-configured)
| Metric | Description |
|--------|-------------|
| `jvm.memory.used` | Heap/non-heap memory |
| `jvm.threads.live` | Live thread count (virtual + platform) |
| `http.server.requests` | HTTP request latency, count, errors |
| `hikaricp.connections.active` | Active DB connections |
| `rabbitmq.connections` | RabbitMQ connection count |

### Custom Metrics Registration Pattern
```java
@Service
@RequiredArgsConstructor
public class XxxServiceImpl {
    private final Counter createCounter;
    private final Timer createTimer;
    
    public XxxServiceImpl(MeterRegistry registry) {
        this.createCounter = Counter.builder("domain.xxx.create.total").register(registry);
        this.createTimer = Timer.builder("domain.xxx.create.duration").register(registry);
    }
    
    public Xxx create(...) {
        return createTimer.record(() -> {
            // ... business logic
            createCounter.increment();
        });
    }
}
```

### Prometheus Endpoint
```yaml
management:
  endpoints:
    web:
      exposure:
        include: health, metrics, prometheus
```

Scrape at `/actuator/prometheus`

---

## Health Checks

### Per-Domain Health Indicators
Each domain module provides a `HealthIndicator`:

| Module | Indicator | Details |
|--------|-----------|---------|
| domain-user | `UserHealthIndicator` | totalUsers |
| domain-post | `PostHealthIndicator` | totalPosts |
| domain-photo | `PhotoHealthIndicator` | totalPhotos |
| domain-comment | `CommentHealthIndicator` | totalComments |
| domain-reaction | `ReactionHealthIndicator` | totalReactions |
| domain-chat | `ChatHealthIndicator` | totalChats |
| domain-message | `MessageHealthIndicator` | totalMessages |
| domain-notification | `NotificationHealthIndicator` | totalNotifications |

### Health Endpoint
```yaml
management:
  endpoint:
    health:
      show-details: when-authorized
  endpoints:
    web:
      exposure:
        include: health
```

Access at `/actuator/health` (requires authentication)

---

## Testing Observability

### Tracing Integration Test
```java
@SpringBootTest
@Testcontainers
class TracingIntegrationTest {
    
    @Autowired Tracer tracer;
    @Autowired TransactionalEventPublisher publisher;
    
    @Test
    void eventFlow_propagatesTraceContext() {
        Span span = tracer.nextSpan().name("test-root").start();
        try (Tracer.SpanInScope ws = tracer.withSpanInScope(span)) {
            var event = new UserRegisteredEvent(UUID.randomUUID(), "user", "u@x.com");
            publisher.publish(event);
        } finally {
            span.end();
        }
        
        // Verify span exported to Zipkin
        await().untilAsserted(() -> {
            List<Span> spans = zipkinClient.getSpans("test-root");
            assertThat(spans).hasSizeGreaterThan(1); // root + child spans
        });
    }
}
```

### Metrics Test
```java
@SpringBootTest
class MetricsTest {
    
    @Autowired MeterRegistry registry;
    @Autowired UserService userService;
    
    @Test
    void followOperation_recordsMetrics() {
        userService.followUser(targetId);
        
        assertThat(registry.get("domain.user.follow.total").counter().count()).isEqualTo(1);
        assertThat(registry.get("domain.user.follow.duration").timer().count()).isEqualTo(1);
    }
}
```

### Health Indicator Test
```java
@ExtendWith(MockitoExtension.class)
class UserHealthIndicatorTest {
    
    @Mock UserRepository userRepository;
    @InjectMocks UserHealthIndicator indicator;
    
    @Test
    void health_givenRepositoryWorks_shouldBeUpWithCount() {
        when(userRepository.count()).thenReturn(42L);
        
        Health health = indicator.health();
        
        assertThat(health.getStatus()).isEqualTo(Status.UP);
        assertThat(health.getDetails()).containsEntry("totalUsers", 42L);
    }
}
```

---

## Dashboards

### Provisioned Grafana Dashboard (Local Dev)

The dev stack (`docker compose -f docker-compose-dev.yml up -d`) runs Grafana at `http://localhost:3001` with a file-provisioned dashboard named **QuietSpace Backend Overview** (uid `quietspace-backend-overview`, folder `QuietSpace`). It contains the four high-signal panels:

| Panel | Prometheus query | Unit |
|-------|------------------|------|
| HTTP Request Rate | `sum(rate(http_server_requests_seconds_count{application="quietspace-backend", uri!~".*/actuator/.*"}[5m]))` | req/s |
| JVM Heap Used | `sum(jvm_memory_used_bytes{application="quietspace-backend", area="heap"})` | bytes |
| CPU Usage | `process_cpu_usage{application="quietspace-backend"}` | percentunit |
| HTTP p95 Latency | `histogram_quantile(0.95, sum by (le) (rate(http_server_requests_seconds_bucket{application="quietspace-backend", uri!~".*/actuator/.*"}[5m])))` | seconds |

Outbox domain event throughput (from the custom Micrometer counter, exposed as `quietspace_outbox_events_total`) can be charted alongside them:

| Panel | Prometheus query | Unit |
|-------|------------------|------|
| Outbox Event Throughput | `sum by (eventType) (rate(quietspace_outbox_events_total[5m]))` | events/s |

Provisioning files tracked in git:

- `monitoring/grafana/provisioning/datasources/prometheus.yml` — Prometheus datasource (`http://prometheus:9090`, uid `prometheus`)
- `monitoring/grafana/provisioning/dashboards/dashboards.yml` — file provider pointing at `/etc/grafana/provisioning/dashboards`
- `monitoring/grafana/provisioning/dashboards/quietspace-overview.json` — dashboard definition

`docker-compose-dev.yml` mounts `./monitoring/grafana/provisioning` at `/etc/grafana/provisioning:ro`. Grafana loads the datasource and dashboard on startup and re-reads dashboard files every 30 seconds. The dashboard is read-only in the UI (`allowUiUpdates: false`); edit the JSON file — Grafana re-reads it within 30 seconds, or restart Grafana to apply immediately.

> **Histogram requirement:** the p95 query requires `http_server_requests_seconds_bucket` series. `application.yml` enables them with `management.metrics.distribution.percentiles-histogram.http.server.requests: true`. Without it, `histogram_quantile` returns no data. Wait for at least two Prometheus scrape intervals (~30 seconds) and generate some non-actuator HTTP traffic (e.g. `curl http://localhost:8080/hello`) before rate/latency panels populate.

#### Setup and verification (manual reference)

1. Start the observability stack:
   ```bash
   docker compose -f docker-compose-dev.yml up -d
   ```
   Prometheus is at `http://localhost:9090`; confirm the `quietspace-backend` target is `UP` at `http://localhost:9090/targets`.
2. Check Grafana health:
   ```bash
   curl -sS -u admin:admin http://localhost:3001/api/health
   ```
   The credentials come from `GF_SECURITY_ADMIN_USER` / `GF_SECURITY_ADMIN_PASSWORD` in `docker-compose-dev.yml`. If `admin/admin` is rejected because an older `grafana-data` volume persisted a different password, reset it:
   ```bash
   docker exec quietspace-grafana grafana cli admin reset-admin-password admin
   ```
3. Reload provisioning after editing dashboard or datasource files:
   ```bash
   docker compose -f docker-compose-dev.yml restart grafana
   ```
4. Verify the dashboard was provisioned:
   ```bash
   curl -sS -u admin:admin 'http://localhost:3001/api/search?type=dash-db'
   ```
   Open `http://localhost:3001/d/quietspace-backend-overview`.
5. Manual UI fallback (only if you cannot restart Grafana): open Grafana → **Dashboards** → **New** → **New dashboard** → add four **Time series** panels using the queries from the table above with the provisioned **Prometheus** datasource. UI-created panels are stored in the Grafana volume and are not tracked in git; prefer editing `quietspace-overview.json` so the setup stays reproducible.

### Grafana Dashboard (Recommended Panels)
| Panel | Query |
|-------|-------|
| Request Rate | `rate(http_server_requests_seconds_count[5m])` |
| Error Rate | `rate(http_server_requests_seconds_count{status=~"5.."}[5m])` |
| Latency p99 | `histogram_quantile(0.99, rate(http_server_requests_seconds_bucket[5m]))` |
| Follow Rate | `rate(domain_user_follow_total[5m])` |
| Event Processing Latency | `histogram_quantile(0.99, rate(domain_event_processing_duration_seconds_bucket[5m]))` |
| Outbox Lag | `time() - max(outbox_event_published_at_timestamp)` |
| Virtual Threads | `jvm_threads_live_threads{virtual="true"}` |
| DB Connections | `hikaricp_connections_active` |
| Post Visibility Lag | `time() - max(post_author_visibility.updated_at)` |

---

## Alerting Rules (Prometheus)
```yaml
groups:
  - name: quietspace-alerts
    rules:
      - alert: HighErrorRate
        expr: rate(http_server_requests_seconds_count{status=~"5.."}[5m]) > 0.05
        for: 5m
        labels:
          severity: critical
        annotations:
          summary: "High HTTP 5xx error rate"
       
      - alert: OutboxLag
        expr: time() - max(outbox_event_published_at_timestamp) > 300
        for: 10m
        labels:
          severity: warning
        annotations:
          summary: "Outbox events not published for 5+ minutes"
       
      - alert: VirtualThreadPinning
        expr: increase(jdk_VirtualThreadPinned_total[5m]) > 10
        for: 5m
        labels:
          severity: warning
        annotations:
          summary: "Virtual thread pinning detected"
       
      - alert: PostVisibilityProjectorLag
        expr: time() - max(post_author_visibility.updated_at_timestamp) > 60
        for: 5m
        labels:
          severity: warning
        annotations:
          summary: "Post visibility projector lagging - events not processed"
```

---

## Observability Decision Log

| Date | Decision | Rationale |
|------|----------|-----------|
| 2026-09-26 | Event-driven feed visibility (ADR 005) | Accepted eventual consistency on privacy changes to enable pagination-correct SQL filtering without cross-module joins |
| 2026-09-26 | Projector metrics `domain.post.visibility.projector.duration` | Track outbox processing latency; alert on lag > 60s |
| 2026-09-26 | Event processing metrics by type | Distinguish latency by event type (privacy vs follow vs registration) |
| 2026-09-26 | Visibility table size gauges | Monitor denormalized table growth; detect projector backlog |