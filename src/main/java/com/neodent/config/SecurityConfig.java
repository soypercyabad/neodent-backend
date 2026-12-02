package com.neodent.config;

import com.neodent.shared.constants.AppConstants;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.List;
import org.springframework.security.core.GrantedAuthority;

@Configuration
public class SecurityConfig {

    @Value("${jwt.secret}")
    private String jwtSecret;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, JwtAuthenticationConverter jwtConverter) throws Exception {
        http
            .cors(cors -> {})
            .csrf(csrf -> csrf.disable())
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth

                /* Públicos */
                .requestMatchers(
                    "/api/health/**",
                    "/api-docs/**",
                    "/swagger-ui/**",
                    "/swagger-ui.html"
                ).permitAll()

                /* Perfil de la cuenta autenticada */
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/auth/me"
                ).authenticated()

                /* Autenticación / registro / activación / visualización de términos */
                .requestMatchers(
                    "/api/auth/**",
                    "/api/terminos-condiciones",
                    "/api/terminos-condiciones/info",
                    "/api/terminos-condiciones/tipos",
                    "/api/terminos-condiciones/archivo/**",
                    "/api/terminos-condiciones/*/ver",
                    "/api/terminos-condiciones/admin/*/ver"
                ).permitAll()

                /* Verificación y aceptación de términos vigentes */
                .requestMatchers(
                    "/api/terminos-condiciones/pendiente",
                    "/api/terminos-condiciones/aceptar"
                ).authenticated()

                /* Catálogo de condiciones y piezas del odontograma */
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/odontograma/condiciones",
                    "/api/odontograma/condiciones/**",
                    "/api/odontograma/piezas",
                    "/api/odontograma/piezas/**"
                ).hasAnyRole(
                    AppConstants.Roles.ADMIN,
                    AppConstants.Roles.RECEPCIONISTA,
                    AppConstants.Roles.ODONTOLOGO,
                    AppConstants.Roles.PACIENTE
                )
                .requestMatchers(
                    HttpMethod.POST,
                    "/api/odontograma/condiciones",
                    "/api/odontograma/condiciones/**"
                ).hasAnyRole(
                    AppConstants.Roles.ADMIN,
                    AppConstants.Roles.ODONTOLOGO
                )
                .requestMatchers(
                    HttpMethod.PUT,
                    "/api/odontograma/condiciones/**",
                    "/api/odontograma/piezas/**"
                ).hasAnyRole(
                    AppConstants.Roles.ADMIN,
                    AppConstants.Roles.ODONTOLOGO
                )
                .requestMatchers(
                    HttpMethod.DELETE,
                    "/api/odontograma/condiciones/**"
                ).hasAnyRole(
                    AppConstants.Roles.ADMIN,
                    AppConstants.Roles.ODONTOLOGO
                )

                /* Catálogos clínicos (alergias, patologías, hábitos, medicamentos) */
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/catalogos-clinicos",
                    "/api/catalogos-clinicos/**"
                ).hasAnyRole(
                    AppConstants.Roles.ADMIN,
                    AppConstants.Roles.RECEPCIONISTA,
                    AppConstants.Roles.ODONTOLOGO,
                    AppConstants.Roles.PACIENTE
                )
                .requestMatchers(
                    HttpMethod.POST,
                    "/api/catalogos-clinicos",
                    "/api/catalogos-clinicos/**"
                ).hasAnyRole(
                    AppConstants.Roles.ADMIN,
                    AppConstants.Roles.ODONTOLOGO
                )
                .requestMatchers(
                    "/api/catalogos-clinicos/**"
                ).hasRole(
                    AppConstants.Roles.ADMIN
                )

                /* Historia clínica y Odontograma */
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/pacientes/*/historia-clinica",
                    "/api/pacientes/*/historia-clinica/**",
                    "/api/pacientes/*/odontograma",
                    "/api/pacientes/*/odontograma/**",
                    "/api/pacientes/*/documentos",
                    "/api/pacientes/*/documentos/**"
                ).hasAnyRole(
                    AppConstants.Roles.ADMIN,
                    AppConstants.Roles.RECEPCIONISTA,
                    AppConstants.Roles.ODONTOLOGO,
                    AppConstants.Roles.PACIENTE
                )
                .requestMatchers(
                    HttpMethod.POST,
                    "/api/pacientes/*/historia-clinica",
                    "/api/pacientes/*/historia-clinica/**",
                    "/api/pacientes/*/odontograma",
                    "/api/pacientes/*/odontograma/**",
                    "/api/pacientes/*/documentos",
                    "/api/pacientes/*/documentos/**"
                ).hasAnyRole(
                    AppConstants.Roles.ADMIN,
                    AppConstants.Roles.ODONTOLOGO,
                    AppConstants.Roles.PACIENTE
                )
                .requestMatchers(
                    HttpMethod.PUT,
                    "/api/pacientes/*/historia-clinica",
                    "/api/pacientes/*/historia-clinica/**",
                    "/api/pacientes/*/odontograma/**"
                ).hasAnyRole(
                    AppConstants.Roles.ADMIN,
                    AppConstants.Roles.ODONTOLOGO,
                    AppConstants.Roles.PACIENTE
                )
                .requestMatchers(
                    HttpMethod.DELETE,
                    "/api/pacientes/*/odontograma/**",
                    "/api/pacientes/*/documentos/**"
                ).hasAnyRole(
                    AppConstants.Roles.ADMIN,
                    AppConstants.Roles.ODONTOLOGO
                )

                /* Consulta de pacientes */
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/pacientes/*/tratamientos",
                    "/api/pacientes/*/tratamientos/**",
                    "/api/pacientes/*/recetas",
                    "/api/pacientes/*/recetas/**"
                ).hasAnyRole(
                    AppConstants.Roles.ADMIN,
                    AppConstants.Roles.RECEPCIONISTA,
                    AppConstants.Roles.ODONTOLOGO,
                    AppConstants.Roles.PACIENTE
                )
                .requestMatchers(
                    "/api/pacientes/*/tratamientos",
                    "/api/pacientes/*/tratamientos/**",
                    "/api/pacientes/*/recetas",
                    "/api/pacientes/*/recetas/**"
                ).hasAnyRole(
                    AppConstants.Roles.ADMIN,
                    AppConstants.Roles.ODONTOLOGO
                )
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/pacientes/**"
                ).hasAnyRole(
                    AppConstants.Roles.ADMIN,
                    AppConstants.Roles.RECEPCIONISTA,
                    AppConstants.Roles.ODONTOLOGO
                )

                /* Gestión de pacientes */
                .requestMatchers(
                    "/api/pacientes/**"
                ).hasAnyRole(
                    AppConstants.Roles.ADMIN,
                    AppConstants.Roles.RECEPCIONISTA
                )

                /* DNI administrativo */
                .requestMatchers(
                    "/api/dni/**"
                ).hasAnyRole(
                    AppConstants.Roles.ADMIN,
                    AppConstants.Roles.RECEPCIONISTA
                )

                /* Citas*/
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/citas/disponibilidad"
                ).hasAnyRole(
                    AppConstants.Roles.ADMIN,
                    AppConstants.Roles.RECEPCIONISTA,
                    AppConstants.Roles.PACIENTE
                )

                /* Crear HOLD y convertir HOLD en una cita PROGRAMADA. */
                .requestMatchers(
                    HttpMethod.POST,
                    "/api/citas/hold",
                    "/api/citas/confirm"
                ).hasAnyRole(
                    AppConstants.Roles.ADMIN,
                    AppConstants.Roles.RECEPCIONISTA,
                    AppConstants.Roles.PACIENTE
                )

                /* Liberar reservas temporales del paciente autenticado. */
                .requestMatchers(
                    HttpMethod.POST,
                    "/api/citas/hold/release"
                ).hasAnyRole(
                    AppConstants.Roles.ADMIN,
                    AppConstants.Roles.RECEPCIONISTA,
                    AppConstants.Roles.PACIENTE
                )

                /* El paciente podrá consultar únicamente sus propias citas.*/
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/citas/mis-citas"
                ).hasRole(
                    AppConstants.Roles.PACIENTE
                )

                /* Agenda propia del odontólogo. */
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/citas/mi-agenda"
                ).hasRole(
                    AppConstants.Roles.ODONTOLOGO
                )

                /* Flujo clínico. Además de SecurityConfig, CitaService ya valida que la cita pertenezca al odontólogo. */
                .requestMatchers(
                    HttpMethod.PUT,
                    "/api/citas/*/iniciar-atencion",
                    "/api/citas/*/finalizar-atencion"
                ).hasRole(
                    AppConstants.Roles.ODONTOLOGO
                )

                /* Gestión administrativa de cita. PACIENTE NO puede hacer esto. */
                .requestMatchers(
                    HttpMethod.PUT,
                    "/api/citas/*/reprogramar",
                    "/api/citas/*/cancelar",
                    "/api/citas/*/confirmar-asistencia",
                    "/api/citas/*/no-asistio"
                ).hasAnyRole(
                    AppConstants.Roles.ADMIN,
                    AppConstants.Roles.RECEPCIONISTA
                )
                
                /* Administración de especialidades: únicamente ADMIN. */
                .requestMatchers(
                    "/api/especialidades/admin",
                    "/api/especialidades/admin/**"
                ).hasRole(
                    AppConstants.Roles.ADMIN
                )

                /* Catálogos de consulta necesarios para el agendamiento. */
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/especialidades",
                    "/api/citas/catalogo/**"
                ).hasAnyRole(
                    AppConstants.Roles.ADMIN,
                    AppConstants.Roles.RECEPCIONISTA,
                    AppConstants.Roles.ODONTOLOGO,
                    AppConstants.Roles.PACIENTE
                )

                /* Crear, editar y cambiar el estado de las especialidades. */
                .requestMatchers(
                    "/api/especialidades",
                    "/api/especialidades/**"
                ).hasRole(
                    AppConstants.Roles.ADMIN
                )

                /* Lectura del catálogo de servicios para personal clínico y administrativo. */
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/servicios"
                ).hasAnyRole(
                    AppConstants.Roles.ADMIN,
                    AppConstants.Roles.RECEPCIONISTA,
                    AppConstants.Roles.ODONTOLOGO
                )

                /* Administración de servicios: únicamente ADMIN. */
                .requestMatchers(
                    "/api/servicios",
                    "/api/servicios/**"
                ).hasRole(
                    AppConstants.Roles.ADMIN
                )

                /* Consultar detalle de una cita según el usuario autenticado. */
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/citas/detalle/*"
                ).hasAnyRole(
                    AppConstants.Roles.ADMIN,
                    AppConstants.Roles.RECEPCIONISTA,
                    AppConstants.Roles.ODONTOLOGO,
                    AppConstants.Roles.PACIENTE
                )

                /* Consultar evolución clínica de una cita. */
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/citas/*/evolucion"
                ).hasAnyRole(
                    AppConstants.Roles.ADMIN,
                    AppConstants.Roles.RECEPCIONISTA,
                    AppConstants.Roles.ODONTOLOGO,
                    AppConstants.Roles.PACIENTE
                )

                /* Consultar agenda administrativa detallada. */
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/citas/agenda-detalle"
                ).hasAnyRole(
                    AppConstants.Roles.ADMIN,
                    AppConstants.Roles.RECEPCIONISTA,
                    AppConstants.Roles.ODONTOLOGO
                )

                /* Cualquier otra operación de citas queda para Administración/Recepción.*/
                .requestMatchers(
                    "/api/citas/**"
                ).hasAnyRole(
                    AppConstants.Roles.ADMIN,
                    AppConstants.Roles.RECEPCIONISTA
                )

                /* Pagos y Comprobantes (Recepción y Administración) */
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/pagos",
                    "/api/pagos/**"
                ).hasAnyRole(
                    AppConstants.Roles.ADMIN,
                    AppConstants.Roles.RECEPCIONISTA,
                    AppConstants.Roles.ODONTOLOGO,
                    AppConstants.Roles.PACIENTE
                )
                .requestMatchers(
                    HttpMethod.POST,
                    "/api/pagos",
                    "/api/pagos/**"
                ).hasAnyRole(
                    AppConstants.Roles.ADMIN,
                    AppConstants.Roles.RECEPCIONISTA
                )

                /* Planes de Tratamiento */
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/tratamientos",
                    "/api/tratamientos/**",
                    "/api/pacientes/*/tratamientos",
                    "/api/pacientes/*/tratamientos/**",
                    "/api/pacientes/*/recetas",
                    "/api/pacientes/*/recetas/**"
                ).hasAnyRole(
                    AppConstants.Roles.ADMIN,
                    AppConstants.Roles.RECEPCIONISTA,
                    AppConstants.Roles.ODONTOLOGO,
                    AppConstants.Roles.PACIENTE
                )
                .requestMatchers(
                    "/api/tratamientos",
                    "/api/tratamientos/**",
                    "/api/pacientes/*/tratamientos",
                    "/api/pacientes/*/tratamientos/**",
                    "/api/pacientes/*/recetas",
                    "/api/pacientes/*/recetas/**"
                ).hasAnyRole(
                    AppConstants.Roles.ADMIN,
                    AppConstants.Roles.ODONTOLOGO
                )

                /* Documentos Clínicos y Radiografías */
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/documentos-clinicos",
                    "/api/documentos-clinicos/**"
                ).hasAnyRole(
                    AppConstants.Roles.ADMIN,
                    AppConstants.Roles.RECEPCIONISTA,
                    AppConstants.Roles.ODONTOLOGO,
                    AppConstants.Roles.PACIENTE
                )
                .requestMatchers(
                    HttpMethod.POST,
                    "/api/documentos-clinicos",
                    "/api/documentos-clinicos/**"
                ).hasAnyRole(
                    AppConstants.Roles.ADMIN,
                    AppConstants.Roles.RECEPCIONISTA,
                    AppConstants.Roles.ODONTOLOGO
                )
                .requestMatchers(
                    HttpMethod.DELETE,
                    "/api/documentos-clinicos",
                    "/api/documentos-clinicos/**"
                ).hasAnyRole(
                    AppConstants.Roles.ADMIN,
                    AppConstants.Roles.ODONTOLOGO
                )

                /* Catálogo activo de tipos de bloqueo */
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/tipos-bloqueo"
                ).hasAnyRole(
                    AppConstants.Roles.ADMIN,
                    AppConstants.Roles.RECEPCIONISTA,
                    AppConstants.Roles.ODONTOLOGO
                )

                /* Administración de tipos de bloqueo */
                .requestMatchers(
                    "/api/tipos-bloqueo/admin",
                    "/api/tipos-bloqueo/admin/**"
                ).hasRole(
                    AppConstants.Roles.ADMIN
                )

                .requestMatchers(
                    HttpMethod.POST,
                    "/api/tipos-bloqueo"
                ).hasRole(
                    AppConstants.Roles.ADMIN
                )

                .requestMatchers(
                    HttpMethod.PUT,
                    "/api/tipos-bloqueo/**"
                ).hasRole(
                    AppConstants.Roles.ADMIN
                )

                .requestMatchers(
                    HttpMethod.PATCH,
                    "/api/tipos-bloqueo/**"
                ).hasRole(
                    AppConstants.Roles.ADMIN
                )

                /* Horarios y bloqueos */
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/horarios/**",
                    "/api/bloqueos/**"
                ).hasAnyRole(
                    AppConstants.Roles.ADMIN,
                    AppConstants.Roles.RECEPCIONISTA,
                    AppConstants.Roles.ODONTOLOGO
                )
                .requestMatchers(
                    "/api/horarios/**",
                    "/api/bloqueos/**"
                ).hasRole(
                    AppConstants.Roles.ADMIN
                )

                /* Fotografías profesionales de odontólogos */
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/odontologos/*/foto"
                )
                .hasAnyRole(
                    AppConstants.Roles.ADMIN,
                    AppConstants.Roles.RECEPCIONISTA,
                    AppConstants.Roles.ODONTOLOGO,
                    AppConstants.Roles.PACIENTE
                )

                /* Usuarios internos */
                .requestMatchers(
                    "/api/usuarios-internos/**"
                ).hasRole(
                    AppConstants.Roles.ADMIN
                )

                /* Catálogo ligero de sedes activas para formularios y selectores */
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/sedes/catalogo"
                ).hasAnyRole(
                    AppConstants.Roles.ADMIN,
                    AppConstants.Roles.RECEPCIONISTA,
                    AppConstants.Roles.ODONTOLOGO,
                    AppConstants.Roles.PACIENTE
                )

                /* Administración de sedes: únicamente ADMIN. */
                .requestMatchers(
                    "/api/sedes",
                    "/api/sedes/**"
                ).hasRole(
                    AppConstants.Roles.ADMIN
                )

                /* Catálogo de roles: solo ADMIN */
                .requestMatchers(
                    "/api/roles",
                    "/api/roles/**",
                    "/api/modulos",
                    "/api/modulos/**"
                ).hasRole(
                    AppConstants.Roles.ADMIN
                )


                /* Administración de términos y condiciones (S3): únicamente ADMIN */
                .requestMatchers(
                    "/api/terminos-condiciones/admin",
                    "/api/terminos-condiciones/admin/**"
                ).hasRole(
                    AppConstants.Roles.ADMIN
                )

                /* Dashboard analítico */
                .requestMatchers(
                    "/api/dashboard/admin",
                    "/api/dashboard/admin/**"
                ).hasRole(
                    AppConstants.Roles.ADMIN
                )
                .requestMatchers(
                    "/api/dashboard/odontologo",
                    "/api/dashboard/odontologo/**"
                ).hasRole(
                    AppConstants.Roles.ODONTOLOGO
                )
                .requestMatchers(
                    "/api/dashboard/recepcion",
                    "/api/dashboard/recepcion/**"
                ).hasAnyRole(
                    AppConstants.Roles.ADMIN,
                    AppConstants.Roles.RECEPCIONISTA
                )

                /* Centro de notificaciones de usuario (Campanita) */
                .requestMatchers(
                    "/api/notificaciones",
                    "/api/notificaciones/**"
                ).authenticated()

                /* Configuración de notificaciones y recordatorios (ADMIN) */
                .requestMatchers(
                    "/api/configuracion/notificaciones",
                    "/api/configuracion/notificaciones/**"
                ).hasRole(
                    AppConstants.Roles.ADMIN
                )

                /* Todo lo no definido explícitamente queda bloqueado.*/
                .anyRequest().denyAll()
            )
            .oauth2ResourceServer(oauth -> oauth.jwt(jwt -> jwt.jwtAuthenticationConverter(jwtConverter)))
            .formLogin(form -> form.disable())
            .httpBasic(basic -> basic.disable());

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public JwtEncoder jwtEncoder() {
        SecretKey key = new SecretKeySpec(jwtSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        return NimbusJwtEncoder.withSecretKey(key).algorithm(MacAlgorithm.HS256).build();
    }

    @Bean
    public JwtDecoder jwtDecoder() {
        SecretKey key = new SecretKeySpec(jwtSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        return NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
    }

    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            List<String> roles = jwt.getClaimAsStringList("roles");
            if (roles == null) {
                return List.of();
            }
            Collection<GrantedAuthority> authorities = roles.stream()
                .map(role -> (GrantedAuthority) new SimpleGrantedAuthority(AppConstants.Roles.PREFIX + role))
                .toList();
            return authorities;
        });
        return converter;
    }
}