package com.MedCore.msgateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.gateway.server.mvc.handler.GatewayRouterFunctions;
import org.springframework.cloud.gateway.server.mvc.handler.HandlerFunctions;
import org.springframework.context.annotation.Bean;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.ServerResponse;

import static org.springframework.cloud.gateway.server.mvc.filter.LoadBalancerFilterFunctions.lb;
import static org.springframework.cloud.gateway.server.mvc.predicate.GatewayRequestPredicates.path;

@SpringBootApplication
public class MsgatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(MsgatewayApplication.class, args);
    }

    /**
     * Crea una ruta que reenvía /api/v1/{recurso}/** al microservicio registrado en Eureka.
     * El filtro lb() usa Spring Cloud LoadBalancer: reparte las peticiones entre TODAS las
     * réplicas registradas (round-robin), lo que permite escalar servicios en Docker Swarm.
     */
    private static RouterFunction<ServerResponse> ruta(String serviceId, String recurso) {
        return GatewayRouterFunctions.route(serviceId)
            .route(path("/api/v1/" + recurso + "/**"), HandlerFunctions.http())
            .filter(lb(serviceId))
            .build();
    }

    @Bean
    public RouterFunction<ServerResponse> routeInsumos() {
        return ruta("msinsumos", "insumos");
    }

    @Bean
    public RouterFunction<ServerResponse> routeUsuarios() {
        return ruta("msusuarios", "usuarios");
    }

    @Bean
    public RouterFunction<ServerResponse> routeCategorias() {
        return ruta("mscategorias", "categorias");
    }

    @Bean
    public RouterFunction<ServerResponse> routeLotes() {
        return ruta("mslotes", "lotes");
    }

    @Bean
    public RouterFunction<ServerResponse> routeMovimientos() {
        return ruta("msmovimientos", "movimientos");
    }

    @Bean
    public RouterFunction<ServerResponse> routeMermas() {
        return ruta("msmermas", "mermas");
    }

    @Bean
    public RouterFunction<ServerResponse> routeEpisodios() {
        return ruta("msepisodios", "episodios");
    }

    @Bean
    public RouterFunction<ServerResponse> routeAlertas() {
        return ruta("msalertas", "alertas");
    }

    @Bean
    public RouterFunction<ServerResponse> routeReportes() {
        return ruta("msreportes", "reportes");
    }
}
