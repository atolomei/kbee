package kbee.api.audit;

import java.time.OffsetDateTime;
import java.util.UUID;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.FetchType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
import javax.persistence.Table;

import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;
import org.hibernate.annotations.Type;
import org.hibernate.annotations.TypeDef;

import com.fasterxml.jackson.databind.JsonNode;
import com.novamens.kbee.security.KbeeUser;
import com.novamens.security.User;

import io.hypersistence.utils.hibernate.type.json.JsonBinaryType;
import kbee.api.model.ApiEventType;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@TypeDef(name = "jsonb", typeClass = JsonBinaryType.class)
@Table(name = "api_audit")
public class AuditEvent {

    @Id
    @Column(name = "event_id", updatable = false)
    private UUID eventId;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, updatable = false)
    private ApiEventType type;

    @ManyToOne(
        fetch = FetchType.LAZY,
        targetEntity = KbeeUser.class
    )
    @Fetch(FetchMode.SELECT)
    @JoinColumn(
        name = "event_user",
        updatable = false,
        nullable = false
    )
    private User user;

    @Column(name = "event_time", nullable = false, updatable = false)
    private OffsetDateTime time;

    @Type(type = "jsonb")
    @Column(
        name = "event_payload",
        nullable = false,
        updatable = false,
        columnDefinition = "jsonb"
    )
    private JsonNode payload;
}