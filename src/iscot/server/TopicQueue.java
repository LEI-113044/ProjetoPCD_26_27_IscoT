package iscot.server;

import iscot.events.Event;
import java.util.LinkedList;

/**
 * Fila de eventos de um tópico numa área.
 */
public class TopicQueue {

    private final LinkedList<Event> eventos = new LinkedList<>();

    /** Produtor: acrescenta um evento ao fim da fila e acorda quem estiver à espera. */
    public synchronized void publish(Event evento) {
        eventos.addLast(evento);
        notifyAll();
    }

    /** Consumidor: espera até haver um evento e tira o da cabeça da fila. */
    public synchronized Event take() throws InterruptedException {
        while (eventos.isEmpty()) {
            wait();
        }
        return eventos.removeFirst();
    }
}