package kbee.api.model;

import java.io.Serializable;
import java.time.OffsetDateTime;
import java.util.UUID;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class ApiEvent<T> implements Serializable {
	private static final long serialVersionUID = 1L;

	private UUID id;
	private T object;
	private ApiEventType type;
	private OffsetDateTime time;
}