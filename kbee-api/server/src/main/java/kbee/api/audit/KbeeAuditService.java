package kbee.api.audit;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import com.novamens.security.User;
import com.novamens.service.SecurityService;
import com.novamens.service.ServiceLocator;

import kbee.api.model.ApiEvent;
import kbee.api.model.ApiEventType;
import kbee.api.model.ApiResponse;
import kbee.api.model.ApiSearch;
import kbee.api.service.AuditService;

public class KbeeAuditService implements AuditService {

    private static final Logger logger =
            Logger.getLogger(KbeeAuditService.class.getName());

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    private final AuditEventDao auditEventDao;

    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    public KbeeAuditService(AuditEventDao auditEventDao) {
        this.auditEventDao = auditEventDao;
    }

    @Override
    public void publish(ApiEvent<?> event) {

        if (event.getId() == null) {
            event.setId(UUID.randomUUID());
        }

        if (event.getTime() == null) {
            event.setTime(OffsetDateTime.now());
        }

        AuditEvent auditEvent = toAuditEvent(event);

        executor.execute(() -> persist(auditEvent));
    }

    @Override
    public <T> ApiResponse<ApiEvent<T>> search(
            ApiEventType type,
            ApiSearch search,
            Class<T> payloadClass) {

        int page = search.getPage() != null
                ? search.getPage() : 0;

        int pageSize = search.getPageSize() != null
                ? search.getPageSize() : 25;

        if (page < 0 || pageSize <= 0) {
            throw new IllegalArgumentException("Invalid pagination");
        }

        int offset = Math.multiplyExact(page, pageSize);

        User user = requireUser();

        OffsetDateTime[] dates = resolveDateRange(search);

        Map<String, String> payloadFilters = new LinkedHashMap<>();

        if (search.getExternalUser() != null) {
            payloadFilters.put("externalUser", search.getExternalUser());
        }

        List<AuditEvent> events = auditEventDao.search(
                type,
                user,
                dates[0],
                dates[1],
                payloadFilters,
                offset,
                pageSize
        );

        long total = auditEventDao.count(
                type,
                user,
                dates[0],
                dates[1],
                payloadFilters
        );

        List<ApiEvent<T>> results = events.stream()
                .map(event -> toApiEvent(event, payloadClass))
                .collect(Collectors.toList());

        ApiResponse<ApiEvent<T>> response = new ApiResponse<>();

        response.setPage(results);
        response.setSize(total);
        response.setOffset(offset);
        response.setPageSize(pageSize);

        return response;
    }
    
    @Override
    public <T> ApiEvent<T> getEvent(
            String id,
            Class<T> payloadClass) {

          AuditEvent event = auditEventDao.get(
                UUID.fromString(id)
        );

        return event != null
                ? toApiEvent(event, payloadClass)
                : null;
    }

    private AuditEvent toAuditEvent(ApiEvent<?> source) {

        AuditEvent event = new AuditEvent();

        event.setEventId(source.getId());
        event.setType(source.getType());
        event.setTime(source.getTime());
        event.setUser(getUser());

        event.setPayload(
        	objectMapper.valueToTree(source.getObject())
        );

        return event;
    }

    private <T> ApiEvent<T> toApiEvent(
            AuditEvent source,
            Class<T> payloadClass) {

        T object = objectMapper.convertValue(
                source.getPayload(),
                payloadClass
        );

        return ApiEvent.<T>builder()
                .id(source.getEventId())
                .type(source.getType())
                .time(source.getTime())
                .object(object)
                .build();
    }

    private OffsetDateTime[] resolveDateRange(ApiSearch search) {

        Object value = search.getFilters() != null
                ? search.getFilters().get("date")
                : null;

        if (value == null) {
            return new OffsetDateTime[] { null, null };
        }

        String[] parts = value.toString()
                .trim()
                .split("\\s+TO\\s+", -1);

        if (parts.length != 2) {
            throw new IllegalArgumentException(
                    "Invalid date range: " + value);
        }

        ZoneId zone = ZoneId.systemDefault();

        OffsetDateTime fromDate = "*".equals(parts[0])
                ? null
                : LocalDate.parse(parts[0])
                        .atStartOfDay(zone)
                        .toOffsetDateTime();

        OffsetDateTime toDate = "*".equals(parts[1])
                ? null
                : LocalDate.parse(parts[1])
                        .plusDays(1)
                        .atStartOfDay(zone)
                        .toOffsetDateTime();

        if (fromDate != null && toDate != null
                && !fromDate.isBefore(toDate)) {

            throw new IllegalArgumentException(
                    "Invalid date range");
        }

        return new OffsetDateTime[] { fromDate, toDate };
    }

    private void persist(AuditEvent event) {

        try {

            auditEventDao.save(event);

        } catch (Exception e) {

            logger.log(
                    Level.SEVERE,
                    "Error persisting audit event: "
                            + event.getEventId(),
                    e
            );
        }
    }

    public void shutdown() {
        executor.shutdown();
    }

    private User requireUser() {

        User user = getUser();

        if (user == null) {
            throw new SecurityException(
                    "Authentication required");
        }

        return user;
    }

    private User getUser() {

        return ServiceLocator
                .getService(SecurityService.class)
                .getSessionUser();
    }
}