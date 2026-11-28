package com.MedCore.msinsumos.event;

import java.time.Instant;

/**
 * Mensaje que ms-insumos publica en la cola SQS cuando el stock de un insumo
 * cae al nivel mínimo o por debajo. Lo consume la función Lambda
 * medcore-procesar-alerta, que registra la alerta en ms-alertas.
 */
public record EventoStockBajo(
        String tipo,
        Long idInsumo,
        String nombre,
        Integer stockActual,
        Integer stockMinimo,
        String nivelPrioridad,
        String fecha,
        String origen) {

    public static final String TIPO = "STOCK_BAJO";

    public static EventoStockBajo de(Long idInsumo, String nombre, int stockActual, int stockMinimo) {
        return new EventoStockBajo(TIPO, idInsumo, nombre, stockActual, stockMinimo,
                prioridad(stockActual, stockMinimo), Instant.now().toString(), "ms-insumos");
    }

    /** CRITICA sin stock; ALTA bajo la mitad del mínimo; MEDIA en el resto de los casos. */
    static String prioridad(int stockActual, int stockMinimo) {
        if (stockActual <= 0) return "CRITICA";
        if (stockActual * 2 <= stockMinimo) return "ALTA";
        return "MEDIA";
    }
}
