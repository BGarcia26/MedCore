package com.MedCore.msgateway.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ApiKeyFilterTest {

    private final ApiKeyFilter filtro = new ApiKeyFilter("clave-secreta", List.of("/actuator/health"));

    private MockHttpServletResponse ejecutar(ApiKeyFilter f, MockHttpServletRequest req, MockFilterChain chain) throws Exception {
        MockHttpServletResponse res = new MockHttpServletResponse();
        f.doFilter(req, res, chain);
        return res;
    }

    @Test
    void rechazaSinHeader() throws Exception {
        MockFilterChain chain = new MockFilterChain();
        var res = ejecutar(filtro, new MockHttpServletRequest("GET", "/api/v1/insumos"), chain);
        assertThat(res.getStatus()).isEqualTo(401);
        assertThat(chain.getRequest()).isNull();
    }

    @Test
    void rechazaClaveIncorrecta() throws Exception {
        var req = new MockHttpServletRequest("GET", "/api/v1/insumos");
        req.addHeader(ApiKeyFilter.HEADER, "otra");
        MockFilterChain chain = new MockFilterChain();
        assertThat(ejecutar(filtro, req, chain).getStatus()).isEqualTo(401);
        assertThat(chain.getRequest()).isNull();
    }

    @Test
    void dejaPasarClaveCorrecta() throws Exception {
        var req = new MockHttpServletRequest("GET", "/api/v1/insumos");
        req.addHeader(ApiKeyFilter.HEADER, "clave-secreta");
        MockFilterChain chain = new MockFilterChain();
        assertThat(ejecutar(filtro, req, chain).getStatus()).isEqualTo(200);
        assertThat(chain.getRequest()).isNotNull();
    }

    @Test
    void healthEsPublico() throws Exception {
        MockFilterChain chain = new MockFilterChain();
        ejecutar(filtro, new MockHttpServletRequest("GET", "/actuator/health"), chain);
        assertThat(chain.getRequest()).isNotNull();
    }

    @Test
    void sinClaveConfiguradaFallaCerrado() throws Exception {
        var sinClave = new ApiKeyFilter("", List.of("/actuator/health"));
        var req = new MockHttpServletRequest("GET", "/api/v1/insumos");
        req.addHeader(ApiKeyFilter.HEADER, "");
        MockFilterChain chain = new MockFilterChain();
        assertThat(ejecutar(sinClave, req, chain).getStatus()).isEqualTo(503);
        assertThat(chain.getRequest()).isNull();
    }
}
