package com.corebarber.turnos.config;

import com.corebarber.turnos.dto.UsuarioActual;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.time.Clock;
import java.util.List;

@Configuration
public class AppConfig implements WebMvcConfigurer {

    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI().info(new Info()
                .title("CoreBarber - Turnos Service")
                .description("Clientes, barberos, servicios, horarios y turnos de la barbería")
                .version("1.0.0"));
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(new HandlerMethodArgumentResolver() {
            @Override
            public boolean supportsParameter(MethodParameter parameter) {
                return UsuarioActual.class.equals(parameter.getParameterType());
            }

            @Override
            public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mav,
                                          NativeWebRequest request, WebDataBinderFactory binderFactory) {
                String rol = request.getHeader(UsuarioActual.HEADER_ROLE);
                String ref = request.getHeader(UsuarioActual.HEADER_REF);
                Long referenciaId = null;
                if (ref != null && !ref.isBlank()) {
                    try {
                        referenciaId = Long.valueOf(ref);
                    } catch (NumberFormatException ignored) {
                        // referencia inválida: se trata como ausente
                    }
                }
                return new UsuarioActual(rol, referenciaId);
            }
        });
    }
}
