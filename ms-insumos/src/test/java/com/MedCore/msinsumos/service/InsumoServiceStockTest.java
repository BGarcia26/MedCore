package com.MedCore.msinsumos.service;

import com.MedCore.msinsumos.event.AlertaStockPublisher;
import com.MedCore.msinsumos.event.EventoStockBajo;
import com.MedCore.msinsumos.model.Insumo;
import com.MedCore.msinsumos.repository.InsumoRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InsumoServiceStockTest {

    @Mock
    private InsumoRepository repository;

    @Mock
    private AlertaStockPublisher publisher;

    @InjectMocks
    private InsumoService service;

    private Insumo insumo(int stock, int minimo) {
        Insumo i = new Insumo();
        i.setIdInsumo(7L);
        i.setNombre("Guantes nitrilo");
        i.setStockActual(stock);
        i.setStockMinimo(minimo);
        return i;
    }

    @Test
    void publicaEventoCuandoElStockCruzaElMinimo() {
        when(repository.findById(7L)).thenReturn(Optional.of(insumo(50, 10)));

        service.actualizarStock(7L, -45);

        ArgumentCaptor<EventoStockBajo> captor = ArgumentCaptor.forClass(EventoStockBajo.class);
        verify(publisher).publicar(captor.capture());
        EventoStockBajo e = captor.getValue();
        assertThat(e.idInsumo()).isEqualTo(7L);
        assertThat(e.stockActual()).isEqualTo(5);
        assertThat(e.stockMinimo()).isEqualTo(10);
        assertThat(e.nivelPrioridad()).isEqualTo("ALTA");
        assertThat(e.tipo()).isEqualTo("STOCK_BAJO");
    }

    @Test
    void noPublicaSiElStockSigueSobreElMinimo() {
        when(repository.findById(7L)).thenReturn(Optional.of(insumo(50, 10)));
        service.actualizarStock(7L, -20);
        verify(publisher, never()).publicar(any());
    }

    @Test
    void noRepiteAlertaSiYaEstabaBajoElMinimo() {
        when(repository.findById(7L)).thenReturn(Optional.of(insumo(8, 10)));
        service.actualizarStock(7L, -3);
        verify(publisher, never()).publicar(any());
    }

    @Test
    void prioridadCriticaSinStock() {
        when(repository.findById(7L)).thenReturn(Optional.of(insumo(12, 10)));
        service.actualizarStock(7L, -12);
        ArgumentCaptor<EventoStockBajo> captor = ArgumentCaptor.forClass(EventoStockBajo.class);
        verify(publisher).publicar(captor.capture());
        assertThat(captor.getValue().nivelPrioridad()).isEqualTo("CRITICA");
    }
}
