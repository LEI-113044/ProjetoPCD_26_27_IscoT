package iscot.client;

import iscot.client.gui.ActuatorWindow;
import iscot.client.gui.LightIcon;
import iscot.enums.Areas;
import iscot.enums.Type;
import iscot.events.AreaLightingOrderEvent;
import iscot.events.Event;
import java.io.IOException;

public class Light {

    /**
     * @param args IP, porto, área
     */
    public static void main(String[] args) throws InterruptedException {
        Client cliente = Client.fromArgs(args, Type.ACTUATOR);
        if (cliente == null) return;
        Areas area = cliente.getArea();

        LightIcon luz = new LightIcon();
        ActuatorWindow janela = new ActuatorWindow("Luz", area, luz);
        janela.registar("Luz iniciada (" + cliente.getDeviceId() + ")");

        // recebe as ordens do servidor, aplica-as e confirma o consumo
        try {
            while (true) {
                Event evento = cliente.receiveEvent();
                if (evento instanceof AreaLightingOrderEvent lightingEvent) {
                    aplicarEvento(janela, luz, lightingEvent);
                }
                // confirma o consumo
                cliente.confirmar(evento);
            }
        } catch (IOException | ClassNotFoundException e) {
            System.err.println("Desconectado do servidor: " + e.getMessage());
        }
    }

    private static void aplicarEvento(ActuatorWindow janela, LightIcon luz, AreaLightingOrderEvent evento) {
        luz.setLigada(evento.isTurnOn());
        janela.registar("Lampada " + (evento.isTurnOn() ? "ligada" : "desligada"));
    }
}