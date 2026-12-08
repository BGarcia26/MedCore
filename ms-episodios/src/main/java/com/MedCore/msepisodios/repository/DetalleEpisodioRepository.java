package com.MedCore.msepisodios.repository;

import com.MedCore.msepisodios.model.DetalleEpisodio;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DetalleEpisodioRepository extends JpaRepository<DetalleEpisodio, Long> {

    /** Query derivada: navega la relación ManyToOne (detalle.episodio.idEpisodio). */
    List<DetalleEpisodio> findByEpisodioIdEpisodio(Long idEpisodio);

    /** Todos los usos de un insumo en atenciones clínicas. */
    List<DetalleEpisodio> findByIdInsumo(Long idInsumo);
}
