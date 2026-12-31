package kbee.api.model;

import java.io.Serializable;
import java.time.OffsetDateTime;
import java.util.UUID;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApiEvent<T> implements Serializable {

    private static final long serialVersionUID = 1L;

    private UUID id;
    private T object;
    private ApiEventType type;
    private OffsetDateTime time;
}
