package iscot.client;

import iscot.client.gui.ACIcon;
import iscot.client.gui.ActuatorWindow;
import iscot.enums.AirConditioningMode;
import iscot.enums.Areas;
import iscot.enums.Type;
import iscot.events.AreaTemperatureOrderEvent;
import iscot.events.Event;
import java.io.IOException;

public class AirConditioner {

    /**
     * @param args IP, porto, área
     */
    public static void main(String[] args) throws InterruptedException {
        Client cliente = Client.fromArgs(args, Type.ACTUATOR);
        if (cliente == null) return;
        Areas area = cliente.getArea();

        ACIcon ac = new ACIcon();
        ActuatorWindow janela = new ActuatorWindow("Ar condicionado", area, ac);
        janela.registar("Ar condicionado iniciado (" + cliente.getDeviceId() + ")");

        // recebe as ordens do servidor, aplica-as e confirma o consumo
        try {
            while (true) {
                Event evento = cliente.receiveEvent();
                if (evento instanceof AreaTemperatureOrderEvent tempOrder) {
                    aplicarEvento(janela, ac, tempOrder);
                }
                // confirma o consumo
                cliente.confirmar(evento);
            }
        } catch (IOException | ClassNotFoundException e) {
            System.err.println("Ar condicionado desconectado: " + e.getMessage());
        }
    }

    private static void aplicarEvento(ActuatorWindow janela, ACIcon ac, AreaTemperatureOrderEvent evento) {
        ac.setModo(evento.getMode());
        janela.registar("Ar condicionado em modo " + evento.getMode());
    }

    private static void desligar(ActuatorWindow janela, ACIcon ac) {
        ac.setModo(AirConditioningMode.Desligado);
        janela.registar("Ar condicionado desligado");
    }
}