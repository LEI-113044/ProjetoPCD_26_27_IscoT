package iscot.server;

import iscot.enums.Areas;
import iscot.enums.Type;
import iscot.coordination.ModifiedCountdownLatch;
import iscot.events.Event;
import iscot.events.HighLevelOrderEvent;
import iscot.events.ReceptionConfirmationMessage;
import iscot.events.RegistrationEvent;
import iscot.events.SensorEvent;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Central server for the IscoT message broker.
 *
 * <p>Accepts remote client connections (sensors, deciders, actuators)
 * and assigns a dedicated thread to manage communication with each client.</p>
 */
public class Server {

    public static final int PORTO = 8080;

    /** Tempo máximo (ms) que o servidor espera pelas confirmações de um evento. */
    private static final int TEMPO_LIMITE = 5000;

    private int idCounter = 1;
    private final List<HandleClient> clients = new ArrayList<>();

    /** Tópico SENSOR: leituras dos sensores, consumidas pelos decisores. Uma fila por área. */
    private final Map<Areas, TopicQueue> filasSensores = new HashMap<>();
    /** Tópico DECIDER: ordens dos decisores, consumidas pelos atuadores. Uma fila por área. */
    private final Map<Areas, TopicQueue> filasOrdens = new HashMap<>();

    public Server() {
        for (Areas area : Areas.values()) {
            filasSensores.put(area, criarFila(Type.DECIDER, area));
            filasOrdens.put(area, criarFila(Type.ACTUATOR, area));
        }
    }

    /** Cria a fila de uma área e arranca o seu distribuidor. */
    private TopicQueue criarFila(Type subscritores, Areas area) {
        TopicQueue fila = new TopicQueue();
        Thread distribuidor = new Thread(() -> distribuir(fila, subscritores, area),
                "Distribuidor-" + subscritores + "-" + area);
        distribuidor.setDaemon(true);
        distribuidor.start();
        return fila;
    }

    /**
     * Processa sequencialmente os eventos da fila: mantém cada evento na cabeça
     * enquanto o entrega aos subscritores e espera pelas confirmações ou pelo timeout;
     * depois remove-o e avança para o seguinte.
     */
    private void distribuir(TopicQueue fila, Type tipo, Areas area) {
        try {
            while (true) {
                Event evento = fila.peek();
                List<HandleClient> destinos = subscritores(tipo, area);

                ModifiedCountdownLatch latch = new ModifiedCountdownLatch(destinos.size());
                for (HandleClient destino : destinos) {
                    destino.entregar(evento, latch);
                }

                latch.await(TEMPO_LIMITE);

                for (HandleClient destino : destinos) {
                    destino.limparPendente(evento);
                }

                System.out.println("Evento concluído [" + area + "]: " + evento);

                fila.removeHead(evento);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Cópia dos clientes de um tipo e área, tirada com o cadeado do servidor. */
    private synchronized List<HandleClient> subscritores(Type tipo, Areas area) {
        List<HandleClient> resultado = new ArrayList<>();
        for (HandleClient client : clients) {
            if (client.clientType == tipo && client.area == area) {
                resultado.add(client);
            }
        }
        return resultado;
    }

    /**
     * Generates a unique device identifier for a registering client.
     *
     * @param type the role of the client component
     * @param area the house area where the component operates
     * @return a unique device identifier string
     */
    private synchronized String generateDeviceId(Type type, Areas area) {
        return type + "-" + area + "-" + (idCounter++);
    }

    private synchronized void registerClient(HandleClient client) {
        clients.add(client);
    }

    private synchronized void unregisterClient(HandleClient client) {
        clients.remove(client);
    }

    /**
     * Dedicated worker thread managing interactions with a single connected client.
     */
    public class HandleClient extends Thread {

        private final Socket socket;
        private ObjectOutputStream out;
        private ObjectInputStream in;
        private String deviceId;
        private Areas area;
        private Type clientType;

        /**
         * Creates a client handler for the specified socket.
         *
         * @param socket the client communication socket
         */
        public HandleClient(Socket socket) {
            this.socket = socket;
        }

        /**
         * Initializes object streams for bidirectional communication.
         *
         * @throws IOException if an I/O error occurs while opening the streams
         */
        private void doConnections() throws IOException {
            out = new ObjectOutputStream(socket.getOutputStream());
            out.flush();
            in = new ObjectInputStream(socket.getInputStream());
        }

        /** Evento entregue a este cliente que ainda aguarda confirmação, e o latch respetivo. */
        private Event pendente;
        private ModifiedCountdownLatch latchPendente;

        private synchronized void sendEvent(Event event) throws IOException {
            out.writeObject(event);
            out.flush();
        }

        /** Chamado pelo distribuidor: envia o evento e fica à espera da confirmação. */
        private synchronized void entregar(Event evento, ModifiedCountdownLatch latch) {
            pendente = evento;
            latchPendente = latch;
            try {
                sendEvent(evento);
            } catch (IOException e) {
                System.err.println("Falha ao enviar para " + deviceId + ": " + e.getMessage());
                libertar();   // este cliente nunca vai confirmar: não vale a pena esperar por ele
            }
        }

        /** Chamado quando chega uma confirmação deste cliente. */
        private synchronized void confirmar(Instant timestampEvento) {
            if (pendente != null && pendente.getTimestamp().equals(timestampEvento)) {
                libertar();
            }
        }

        /** Chamado pelo distribuidor quando o evento termina (por confirmação ou tempo limite). */
        private synchronized void limparPendente(Event evento) {
            if (pendente == evento) {
                pendente = null;
                latchPendente = null;
            }
        }

        /** Conta este cliente como despachado no latch do evento pendente. */
        private synchronized void libertar() {
            if (latchPendente != null) {
                latchPendente.countdown();
            }
            pendente = null;
            latchPendente = null;
        }

        @Override
        public void run() {
            try {
                doConnections();

                Object received = in.readObject();
                if (!(received instanceof RegistrationEvent regEvent)) {
                    System.err.println("Rejected: first message must be a RegistrationEvent.");
                    return;
                }

                if (regEvent.getSourceType() == null || regEvent.getArea() == null) {
                    System.err.println("Rejected: invalid Type or Area.");
                    return;
                }

                this.clientType = regEvent.getSourceType();
                this.area = regEvent.getArea();
                this.deviceId = generateDeviceId(clientType, area);
                setName("ClientThread-" + deviceId);
                System.out.println("Client registered: " + deviceId + " [" + clientType + " in " + area + "]");

                RegistrationEvent ack = new RegistrationEvent(this.area, this.clientType, this.deviceId);
                out.writeObject(ack);
                out.flush();

                registerClient(this);

                while (true) {
                    Event event = (Event) in.readObject();
                    System.out.println("Received from " + deviceId + ": " + event);
                    if (event instanceof SensorEvent) {
                        filasSensores.get(event.getArea()).publish(event);
                    } else if (event instanceof HighLevelOrderEvent) {
                        filasOrdens.get(event.getArea()).publish(event);
                    } else if (event instanceof ReceptionConfirmationMessage confirmacao) {
                        confirmar(confirmacao.getEventTimestamp());
                    }
                }
            } catch (IOException | ClassNotFoundException e) {
                System.out.println("Client disconnected: " + (deviceId != null ? deviceId : socket.getRemoteSocketAddress()));
            } finally {
                unregisterClient(this);
                libertar();   // se saiu a meio de um evento, o distribuidor não fica à espera dele
                try {
                    socket.close();
                } catch (IOException ignored) {}
            }
        }
    }

    /**
     * Starts the server loop to listen for and accept incoming connections.
     *
     * @throws IOException if an error occurs when opening or accepting on the socket
     */
    public void startServing() throws IOException {
        try (ServerSocket ss = new ServerSocket(PORTO)) {
            System.out.println("IscoT Server listening on port " + PORTO + "...");
            while (true) {
                Socket socket = ss.accept();
                new HandleClient(socket).start();
            }
        }
    }


    public static void main(String[] args) {
        try {
            new Server().startServing();
        } catch (IOException e) {
            System.err.println("Server error: " + e.getMessage());
        }
    }
}