package iscot.events;

import iscot.enums.Areas;
import iscot.enums.Type;

import java.io.Serial;
import java.time.Instant;

/**
 * Confirmação, enviada por um decisor ou atuador, de que consumiu um evento.
 *
 * <p> O evento é identificado pelo seu timestamp de criação.</p>
 */
public class ReceptionConfirmationMessage extends Event {
    @Serial
    private static final long serialVersionUID = 1L;

    private final String event;
    private final Instant eventTimestamp;
    private final String deviceId;
    private final String status;

    public ReceptionConfirmationMessage(Areas area, Type sourceType, Event recebido, String deviceId, String status) {
        super(area, sourceType);
        this.event = recebido.getClass().getSimpleName();
        this.eventTimestamp = recebido.getTimestamp();
        this.deviceId = deviceId;
        this.status = status;
    }

    public String getEvent() { return event; }
    public Instant getEventTimestamp() { return eventTimestamp; }
    public String getDeviceId() { return deviceId; }
    public String getStatus() { return status; }

    @Override
    public String toString() {
        return "ReceptionConfirmationMessage{event=" + event + ", deviceId=" + deviceId + ", status=" + status + '}';
    }
}