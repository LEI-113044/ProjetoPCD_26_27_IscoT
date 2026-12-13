package iscot.client;

import iscot.enums.AirConditioningMode;
import iscot.enums.Areas;
import iscot.enums.Type;
import iscot.events.AreaIrrigationOrderEvent;
import iscot.events.AreaLightingOrderEvent;
import iscot.events.AreaTemperatureOrderEvent;
import iscot.events.AreaVentilationOrderEvent;
import iscot.events.Event;
import iscot.events.GroundMoistureSensorEvent;
import iscot.events.HighLevelOrderEvent;
import iscot.events.HumiditySensorEvent;
import iscot.events.LightSensorEvent;
import iscot.events.TemperatureSensorEvent;
import java.io.IOException;

/**
 * Decisor de uma área: recebe as leituras dos sensores dessa área
 * e publica as ordens de alto nível para os atuadores.
 */
public class Decider {

    private static final double LUZ_MINIMA = 30;          // abaixo: acender as luzes
    private static final double HUMIDADE_MAXIMA = 70;     // acima: ventilar
    private static final double SOLO_MINIMO = 30;         // abaixo: regar
    private static final double TEMPERATURA_MAXIMA = 25;  // acima: arrefecer
    private static final double TEMPERATURA_MINIMA = 18;  // abaixo: aquecer

    public static void main(String[] args) throws IOException, ClassNotFoundException {
        Client cliente = Client.fromArgs(args, Type.DECIDER);
        if (cliente == null) {
            return;
        }

        while (true) {
            Event evento = cliente.receiveEvent();

            HighLevelOrderEvent ordem = decidir(evento);
            if (ordem != null) {
                System.out.println("Leitura " + evento + " -> ordem " + ordem);
                cliente.sendEvent(ordem);
            }

            // confirma ao servidor que consumiu a leitura
            cliente.confirmar(evento);
        }
    }

    /** Aplica as regras da casa a uma leitura; devolve a ordem a enviar, ou null se não houver. */
    private static HighLevelOrderEvent decidir(Event evento) {
        Areas area = evento.getArea();

        if (evento instanceof LightSensorEvent leitura) {
            return new AreaLightingOrderEvent(area, leitura.getLight() < LUZ_MINIMA);
        }
        if (evento instanceof HumiditySensorEvent leitura) {
            return new AreaVentilationOrderEvent(area, leitura.getHumidity() > HUMIDADE_MAXIMA);
        }
        if (evento instanceof GroundMoistureSensorEvent leitura) {
            // a rega só existe no jardim
            if (area != Areas.Garden) return null;
            return new AreaIrrigationOrderEvent(leitura.getGroundMoisture() < SOLO_MINIMO);
        }
        if (evento instanceof TemperatureSensorEvent leitura) {
            if (leitura.getTemperature() > TEMPERATURA_MAXIMA) {
                return new AreaTemperatureOrderEvent(area, AirConditioningMode.Frio);
            }
            if (leitura.getTemperature() < TEMPERATURA_MINIMA) {
                return new AreaTemperatureOrderEvent(area, AirConditioningMode.Aquecimento);
            }
            // temperatura confortável: nada a fazer
        }
        return null;
    }
}