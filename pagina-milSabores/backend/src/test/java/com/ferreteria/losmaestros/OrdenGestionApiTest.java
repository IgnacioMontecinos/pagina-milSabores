package com.ferreteria.losmaestros;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ferreteria.losmaestros.domain.Producto;
import com.ferreteria.losmaestros.domain.Usuario;
import com.ferreteria.losmaestros.repository.OrdenRepository;
import com.ferreteria.losmaestros.repository.ProductoRepository;
import com.ferreteria.losmaestros.repository.UsuarioRepository;
import com.ferreteria.losmaestros.security.JwtService;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OrdenGestionApiTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtService jwtService;
    @Autowired private ProductoRepository productos;
    @Autowired private OrdenRepository ordenes;
    @Autowired private UsuarioRepository usuarios;
    @Autowired private PasswordEncoder codificador;
    @Autowired private ObjectMapper objectMapper;

    @BeforeEach
    void limpiarOrdenes() {
        ordenes.deleteAll();
        asegurarUsuario("cliente2", "Cliente Dos", "ROLE_USER");
    }

    private void asegurarUsuario(String username, String nombre, String rol) {
        if (usuarios.findByUsername(username).isEmpty()) {
            Usuario usuario = new Usuario();
            usuario.setUsername(username);
            usuario.setPassword(codificador.encode("User123!"));
            usuario.setNombre(nombre);
            usuario.setRol(rol);
            usuario.setActivo(true);
            usuarios.save(usuario);
        }
    }

    private String token(String username, String rol) {
        return jwtService.generarToken(new UsernamePasswordAuthenticationToken(
                username, null, List.of(new SimpleGrantedAuthority(rol))));
    }

    private Producto producto(String codigo) {
        return productos.findAll().stream().filter(p -> codigo.equals(p.getCodigo())).findFirst().orElseThrow();
    }

    private long crearOrden(String username, Long productoId, int cantidad) throws Exception {
        String body = """
                {
                  "nombreContacto": "Cliente",
                  "telefonoContacto": "+56911111111",
                  "tipoEntrega": "RETIRO_EN_TIENDA",
                  "items": [{"productoId": %d, "cantidad": %d}]
                }
                """.formatted(productoId, cantidad);
        String respuesta = mockMvc.perform(post("/api/ordenes")
                        .header("Authorization", "Bearer " + token(username, "ROLE_USER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        JsonNode json = objectMapper.readTree(respuesta);
        return json.get("id").asLong();
    }

    @Test
    void misOrdenesDevuelveSoloLasDelUsuarioYOrdenadas() throws Exception {
        Producto p1 = producto("HM-001");
        Producto p2 = producto("HM-002");
        long id1 = crearOrden("user", p1.getId(), 1);
        Thread.sleep(5);
        long id2 = crearOrden("user", p2.getId(), 1);
        crearOrden("cliente2", p1.getId(), 1);

        mockMvc.perform(get("/api/ordenes/mias")
                        .header("Authorization", "Bearer " + token("user", "ROLE_USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(id2))
                .andExpect(jsonPath("$[1].id").value(id1));
    }

    @Test
    void misOrdenesVacioDevuelveListaVacia() throws Exception {
        mockMvc.perform(get("/api/ordenes/mias")
                        .header("Authorization", "Bearer " + token("cliente2", "ROLE_USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void detallePermiteOwnerYAdminYBloqueaOtroCliente() throws Exception {
        long id = crearOrden("user", producto("HE-001").getId(), 1);

        mockMvc.perform(get("/api/ordenes/" + id)
                        .header("Authorization", "Bearer " + token("user", "ROLE_USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id));

        mockMvc.perform(get("/api/ordenes/" + id)
                        .header("Authorization", "Bearer " + token("admin", "ROLE_ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id));

        mockMvc.perform(get("/api/ordenes/" + id)
                        .header("Authorization", "Bearer " + token("cliente2", "ROLE_USER")))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/ordenes/999999")
                        .header("Authorization", "Bearer " + token("admin", "ROLE_ADMIN")))
                .andExpect(status().isNotFound());
    }

    @Test
    void adminListaYFiltraPorEstado() throws Exception {
        long id = crearOrden("user", producto("MC-001").getId(), 1);
        crearOrden("cliente2", producto("MC-002").getId(), 1);

        mockMvc.perform(get("/api/admin/ordenes")
                        .header("Authorization", "Bearer " + token("admin", "ROLE_ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        mockMvc.perform(get("/api/admin/ordenes?estado=RECIBIDA")
                        .header("Authorization", "Bearer " + token("admin", "ROLE_ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        mockMvc.perform(patch("/api/admin/ordenes/" + id + "/estado")
                        .header("Authorization", "Bearer " + token("admin", "ROLE_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\":\"EN_PREPARACION\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/admin/ordenes?estado=EN_PREPARACION")
                        .header("Authorization", "Bearer " + token("admin", "ROLE_ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(id));

        mockMvc.perform(get("/api/admin/ordenes")
                        .header("Authorization", "Bearer " + token("user", "ROLE_USER")))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/admin/ordenes?estado=INVALIDA")
                        .header("Authorization", "Bearer " + token("admin", "ROLE_ADMIN")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void transicionesValidasEInvalidas() throws Exception {
        long id = crearOrden("user", producto("PA-001").getId(), 1);

        mockMvc.perform(patch("/api/admin/ordenes/" + id + "/estado")
                        .header("Authorization", "Bearer " + token("admin", "ROLE_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\":\"LISTA\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/admin/ordenes/" + id + "/estado")
                        .header("Authorization", "Bearer " + token("admin", "ROLE_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\":\"EN_PREPARACION\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("EN_PREPARACION"));

        mockMvc.perform(patch("/api/admin/ordenes/" + id + "/estado")
                        .header("Authorization", "Bearer " + token("admin", "ROLE_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\":\"LISTA\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/admin/ordenes/" + id + "/estado")
                        .header("Authorization", "Bearer " + token("admin", "ROLE_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\":\"ENTREGADA\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/admin/ordenes/" + id + "/estado")
                        .header("Authorization", "Bearer " + token("admin", "ROLE_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\":\"CANCELADA\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/admin/ordenes/" + id + "/estado")
                        .header("Authorization", "Bearer " + token("user", "ROLE_USER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\":\"CANCELADA\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void cancelarRestauraStockYNoPermiteDobleCancelacion() throws Exception {
        Producto producto = producto("PA-002");
        int stockInicial = producto.getStock();
        long id = crearOrden("user", producto.getId(), 2);

        Producto trasCrear = productos.findById(producto.getId()).orElseThrow();
        assertEquals(stockInicial - 2, trasCrear.getStock());

        mockMvc.perform(patch("/api/admin/ordenes/" + id + "/estado")
                        .header("Authorization", "Bearer " + token("admin", "ROLE_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\":\"CANCELADA\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("CANCELADA"));

        Producto restaurado = productos.findById(producto.getId()).orElseThrow();
        assertEquals(stockInicial, restaurado.getStock());

        mockMvc.perform(patch("/api/admin/ordenes/" + id + "/estado")
                        .header("Authorization", "Bearer " + token("admin", "ROLE_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\":\"CANCELADA\"}"))
                .andExpect(status().isBadRequest());

        Producto trasSegundoIntento = productos.findById(producto.getId()).orElseThrow();
        assertEquals(stockInicial, trasSegundoIntento.getStock());
    }
}
