package com.MedCore.msepisodios;

import com.MedCore.msepisodios.model.DetalleEpisodio;
import com.MedCore.msepisodios.model.Episodio;
import com.MedCore.msepisodios.repository.DetalleEpisodioRepository;
import com.MedCore.msepisodios.repository.EpisodioRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

/** Verifica el mapeo JPA OneToMany / ManyToOne entre Episodio y DetalleEpisodio (BD H2 en memoria). */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:relacion;DB_CLOSE_DELAY=-1",
        "spring.datasource.driverClassName=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "eureka.client.enabled=false"
})
@Transactional
class EpisodioRelacionTest {

    @Autowired
    private EpisodioRepository episodios;

    @Autowired
    private DetalleEpisodioRepository detalles;

    @Autowired
    private EntityManager em;

    private Episodio nuevoEpisodio() {
        Episodio e = new Episodio();
        e.setNombrePaciente("Ana Pérez");
        e.setRutPaciente("12345678-9");
        e.setIdMedico(1L);
        e.setDescripcion("Curación de herida");
        DetalleEpisodio guantes = new DetalleEpisodio();
        guantes.setIdInsumo(10L);
        guantes.setCantidad(2);
        DetalleEpisodio gasas = new DetalleEpisodio();
        gasas.setIdInsumo(11L);
        gasas.setCantidad(5);
        e.agregarDetalle(guantes);
        e.agregarDetalle(gasas);
        return e;
    }

    @Test
    void guardaLosDetallesEnCascadaConLaClaveForanea() {
        Long id = episodios.save(nuevoEpisodio()).getIdEpisodio();
        em.flush();
        em.clear();

        Episodio leido = episodios.findById(id).orElseThrow();
        assertThat(leido.getDetalles()).hasSize(2);
        assertThat(leido.getDetalles()).allSatisfy(d -> assertThat(d.getEpisodio().getIdEpisodio()).isEqualTo(id));
        assertThat(detalles.findByEpisodioIdEpisodio(id)).extracting(DetalleEpisodio::getIdInsumo)
                .containsExactlyInAnyOrder(10L, 11L);
    }

    @Test
    void alEliminarElEpisodioSeEliminanSusDetalles() {
        Long id = episodios.save(nuevoEpisodio()).getIdEpisodio();
        em.flush();

        episodios.deleteById(id);
        em.flush();

        assertThat(detalles.findByEpisodioIdEpisodio(id)).isEmpty();
    }

    @Test
    void quitarUnDetalleDeLaListaLoBorraDeLaBase() {
        Episodio e = episodios.save(nuevoEpisodio());
        em.flush();

        e.getDetalles().remove(0);
        em.flush();
        em.clear();

        assertThat(detalles.findByEpisodioIdEpisodio(e.getIdEpisodio())).hasSize(1);
    }
}
