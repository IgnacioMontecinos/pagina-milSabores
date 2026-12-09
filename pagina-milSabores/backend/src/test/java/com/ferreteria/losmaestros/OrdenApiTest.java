package com.ferreteria.losmaestros;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ferreteria.losmaestros.domain.Producto;
import com.ferreteria.losmaestros.repository.OrdenRepository;
import com.ferreteria.losmaestros.repository.ProductoRepository;
import com.ferreteria.losmaestros.repository.UsuarioRepository;
import com.ferreteria.losmaestros.security.JwtService;
import java.math.BigDecimal;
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

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OrdenApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private ProductoRepository productos;

    @Autowired
    private OrdenRepository ordenes;

    @Autowired
    private UsuarioRepository usuarios;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void limpiarOrdenes() {
        ordenes.deleteAll();
    }

    private String token(String username, String rol) {
        return jwtService.generarToken(new UsernamePasswordAuthenticationToken(
                username,
                null,
                List.of(new SimpleGrantedAuthority(rol))));
    }

    private Producto producto(String codigo) {
        return productos.findAll().stream()
                .filter(p -> codigo.equals(p.getCodigo()))
                .findFirst()
                .orElseThrow();
    }

    private String crearOrdenJson(Long productoId, int cantidad, BigDecimal precioManipulado, BigDecimal totalManipulado) {
        String precio = precioManipulado == null ? "" : ",\"precioUnitario\":" + precioManipulado;
        String total = totalManipulado == null ? "" : ",\"total\":" + totalManipulado;
        return """
                {
                  "nombreContacto": "Camila Perez",
                  "telefonoContacto": "+56912345678",
                  "correoContacto": "camila@correo.cl",
                  "tipoEntrega": "RETIRO_EN_TIENDA",
                  "direccionEntrega": null,
                  "comunaEntrega": null,
                  "regionEntrega": null,
                  "comentarios": "Retiro en la tarde"%s,
                  "items": [
                    {"productoId": %d, "cantidad": %d%s}
                  ]
                }
                """.formatted(total, productoId, cantidad, precio);
    }

    @Test
    void clienteAutenticadoCreaOrdenYDescuentaStock() throws Exception {
        Producto producto = producto("HM-001");
        int stockInicial = producto.getStock();
        BigDecimal precioInicial = producto.getPrecio();

        String respuesta = mockMvc.perform(post("/api/ordenes")
                        .header("Authorization", "Bearer " + token("user", "ROLE_USER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(crearOrdenJson(producto.getId(), 2, new BigDecimal("1.00"), new BigDecimal("1.00"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.numero").isNotEmpty())
                .andExpect(jsonPath("$.estado").value("RECIBIDA"))
                .andExpect(jsonPath("$.total").value(precioInicial.multiply(BigDecimal.valueOf(2)).doubleValue()))
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].productoId").value(producto.getId()))
                .andExpect(jsonPath("$.items[0].nombreProducto").value(producto.getNombre()))
                .andExpect(jsonPath("$.items[0].precioUnitario").value(precioInicial.doubleValue()))
                .andExpect(jsonPath("$.items[0].subtotal").value(precioInicial.multiply(BigDecimal.valueOf(2)).doubleValue()))
                .andReturn().getResponse().getContentAsString();

        JsonNode json = objectMapper.readTree(respuesta);
        Long ordenId = json.get("id").asLong();

        Producto actualizado = productos.findById(producto.getId()).orElseThrow();
        assertEquals(stockInicial - 2, actualizado.getStock());

        var orden = ordenes.findById(ordenId).orElseThrow();
        var usuarioOrden = usuarios.findById(orden.getUsuario().getId()).orElseThrow();
        assertEquals("user", usuarioOrden.getUsername());
        assertEquals(0, precioInicial.multiply(BigDecimal.valueOf(2)).compareTo(orden.getTotal()));
        assertTrue(orden.getNumero().startsWith("MS-"));
    }

    @Test
    void stockInsuficienteDevuelve400YNoCreaOrdenNiDescuenta() throws Exception {
        Producto producto = producto("HE-003");
        int stockInicial = producto.getStock();
        long ordenesAntes = ordenes.count();

        mockMvc.perform(post("/api/ordenes")
                        .header("Authorization", "Bearer " + token("user", "ROLE_USER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(crearOrdenJson(producto.getId(), stockInicial + 100, null, null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").exists());

        Producto actualizado = productos.findById(producto.getId()).orElseThrow();
        assertEquals(stockInicial, actualizado.getStock());
        assertEquals(ordenesAntes, ordenes.count());
    }

    @Test
    void productoInexistenteDevuelve404YHaceRollbackCompleto() throws Exception {
        Producto producto = producto("HM-002");
        int stockInicial = producto.getStock();
        long ordenesAntes = ordenes.count();

        String body = """
                {
                  "nombreContacto": "Camila Perez",
                  "telefonoContacto": "+56912345678",
                  "tipoEntrega": "RETIRO_EN_TIENDA",
                  "items": [
                    {"productoId": %d, "cantidad": 1},
                    {"productoId": 999999, "cantidad": 1}
                  ]
                }
                """.formatted(producto.getId());

        mockMvc.perform(post("/api/ordenes")
                        .header("Authorization", "Bearer " + token("user", "ROLE_USER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isNotFound());

        Producto actualizado = productos.findById(producto.getId()).orElseThrow();
        assertEquals(stockInicial, actualizado.getStock());
        assertEquals(ordenesAntes, ordenes.count());
    }

    @Test
    void itemsVaciosCantidadInvalidaYSinAuthSonRechazados() throws Exception {
        Producto producto = producto("HM-001");

        mockMvc.perform(post("/api/ordenes")
                        .header("Authorization", "Bearer " + token("user", "ROLE_USER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nombreContacto": "Camila Perez",
                                  "telefonoContacto": "+56912345678",
                                  "tipoEntrega": "RETIRO_EN_TIENDA",
                                  "items": []
                                }
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/ordenes")
                        .header("Authorization", "Bearer " + token("user", "ROLE_USER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(crearOrdenJson(producto.getId(), 0, null, null)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/ordenes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(crearOrdenJson(producto.getId(), 1, null, null)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void despachoSinDireccionEsRechazado() throws Exception {
        Producto producto = producto("HM-001");

        mockMvc.perform(post("/api/ordenes")
                        .header("Authorization", "Bearer " + token("user", "ROLE_USER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nombreContacto": "Camila Perez",
                                  "telefonoContacto": "+56912345678",
                                  "tipoEntrega": "DESPACHO",
                                  "items": [{"productoId": %d, "cantidad": 1}]
                                }
                                """.formatted(producto.getId())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    void idsDuplicadosSeConsolidanYDescuentanUnaSolaVez() throws Exception {
        Producto producto = producto("MC-002");
        int stockInicial = producto.getStock();
        BigDecimal precio = producto.getPrecio();

        mockMvc.perform(post("/api/ordenes")
                        .header("Authorization", "Bearer " + token("user", "ROLE_USER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nombreContacto": "Camila Perez",
                                  "telefonoContacto": "+56912345678",
                                  "tipoEntrega": "RETIRO_EN_TIENDA",
                                  "items": [
                                    {"productoId": %d, "cantidad": 1},
                                    {"productoId": %d, "cantidad": 2}
                                  ]
                                }
                                """.formatted(producto.getId(), producto.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].cantidad").value(3))
                .andExpect(jsonPath("$.total").value(precio.multiply(BigDecimal.valueOf(3)).doubleValue()));

        Producto actualizado = productos.findById(producto.getId()).orElseThrow();
        assertEquals(stockInicial - 3, actualizado.getStock());
    }
}
