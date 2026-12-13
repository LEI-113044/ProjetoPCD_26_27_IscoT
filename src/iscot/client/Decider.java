package iscot.client;

import iscot.enums.Type;
import iscot.events.AreaLightingOrderEvent;
import iscot.events.Event;
import iscot.events.LightSensorEvent;
import java.io.IOException;

public class Decider {

    public static void main(String[] args) throws IOException, ClassNotFoundException {
        Client cliente = Client.fromArgs(args, Type.DECIDER);

        if (cliente == null) {
            return;
        }

        while (true) {
            Event evento = cliente.receiveEvent();
            if (evento instanceof LightSensorEvent leitura) {
                boolean ligar = leitura.getLight() < 30;

                cliente.sendEvent(
                        new AreaLightingOrderEvent(
                                leitura.getArea(),
                                ligar
                        )
                );
            }

            // confirma ao servidor que consumiu a leitura
            cliente.confirmar(evento);
        }
    }
}