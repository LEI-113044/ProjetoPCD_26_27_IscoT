package iscot.client;

import iscot.client.gui.ActuatorWindow;
import iscot.client.gui.VentilatorIcon;
import iscot.enums.Areas;
import iscot.enums.Type;
import iscot.events.AreaVentilationOrderEvent;
import iscot.events.Event;
import java.io.IOException;

public class Ventilator {

    /**
     * @param args IP, porto, área
     */
    public static void main(String[] args) throws InterruptedException {
        Client cliente = Client.fromArgs(args, Type.ACTUATOR);
        if (cliente == null) return;
        Areas area = cliente.getArea();

        VentilatorIcon ventilador = new VentilatorIcon();
        ActuatorWindow janela = new ActuatorWindow("Ventilador", area, ventilador);
        janela.registar("Ventilador iniciado (" + cliente.getDeviceId() + ")");

        // recebe as ordens do servidor, aplica-as e confirma o consumo
        try {
            while (true) {
                Event evento = cliente.receiveEvent();
                if (evento instanceof AreaVentilationOrderEvent ventilationEvent) {
                    aplicarEvento(janela, ventilador, ventilationEvent);
                }
                // confirma o consumo
                cliente.confirmar(evento);
            }
        } catch (IOException | ClassNotFoundException e) {
            System.err.println("Desconectado do servidor: " + e.getMessage());
        }

    }

    private static void aplicarEvento(ActuatorWindow janela, VentilatorIcon ventilador, AreaVentilationOrderEvent evento) {
        ventilador.setLigado(evento.isTurnOn());
        janela.registar("Ventilador " + (evento.isTurnOn() ? "ligado" : "desligado"));
    }
}