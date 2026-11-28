package com.MedCore.msinsumos.event;

/** Productor de eventos de stock bajo (desacopla el servicio del broker de mensajería). */
public interface AlertaStockPublisher {

    void publicar(EventoStockBajo evento);
}
