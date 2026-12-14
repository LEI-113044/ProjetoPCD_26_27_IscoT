package iscot.client;

import iscot.client.gui.ActuatorWindow;
import iscot.client.gui.IrrigationIcon;
import iscot.enums.Areas;
import iscot.enums.Type;
import iscot.events.AreaIrrigationOrderEvent;
import iscot.events.Event;
import java.io.IOException;

public class Irrigation {

    /**
     * @param args IP, porto, área (a rega só existe no jardim: Garden)
     */
    public static void main(String[] args) throws InterruptedException {
        // verificar a área antes de se registar no servidor
        if (args.length == 3 && !args[2].equals(Areas.Garden.name())) {
            System.err.println("A rega só pode ser instalada na área Garden.");
            return;
        }

        Client cliente = Client.fromArgs(args, Type.ACTUATOR);
        if (cliente == null) return;
        Areas area = cliente.getArea();

        IrrigationIcon rega = new IrrigationIcon();
        ActuatorWindow janela = new ActuatorWindow("Rega", area, rega);
        janela.registar("Rega iniciada (" + cliente.getDeviceId() + ")");

        // recebe as ordens do servidor, aplica as e confirma o consumo
        try {
            while (true) {
                Event evento = cliente.receiveEvent();
                if (evento instanceof AreaIrrigationOrderEvent irrigationEvent) {
                    aplicarEvento(janela, rega, irrigationEvent);
                }
                // confirma o consumo
                cliente.confirmar(evento);
            }
        } catch (IOException | ClassNotFoundException e) {
            System.err.println("Desconectado do servidor: " + e.getMessage());
        }
    }

    private static void aplicarEvento(ActuatorWindow janela, IrrigationIcon rega, AreaIrrigationOrderEvent evento) {
        rega.setAtiva(evento.isTurnOn());
        janela.registar("Rega " + (evento.isTurnOn() ? "ligada" : "desligada"));
    }
}