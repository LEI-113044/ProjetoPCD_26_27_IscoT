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

    /** Espera até haver um evento e devolve a cabeça da fila sem a remover. */
    public synchronized Event peek() throws InterruptedException {
        while (eventos.isEmpty()) {
            wait();
        }
        return eventos.getFirst();
    }

    /** Consumidor: Remove da cabeça o evento esperado. Lança IllegalStateException se não for a cabeça. */
    public synchronized void removeHead(Event expected) {
        if (eventos.isEmpty() || eventos.getFirst() != expected) {
            throw new IllegalStateException("O evento esperado já não está na cabeça da fila.");
        }
        eventos.removeFirst();
    }
}