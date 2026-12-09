package com.ferreteria.losmaestros;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ferreteria.losmaestros.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RegistroUsuarioApiTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UsuarioRepository usuarios;
    @Autowired private PasswordEncoder codificador;
    @Autowired private ObjectMapper objectMapper;

    @Test
    void registroCreaUsuarioClienteConPasswordHashYPermiteLogin() throws Exception {
        String username = "nuevo" + System.nanoTime();
        String body = objectMapper.writeValueAsString(Map.of(
                "username", username,
                "password", "Clave123!",
                "nombre", "Nuevo Cliente"
        ));

        mockMvc.perform(post("/auth/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.username").value(username))
                .andExpect(jsonPath("$.authorities[0]").value("ROLE_USER"));

        var guardado = usuarios.findByUsername(username).orElseThrow();
        assertNotEquals("Clave123!", guardado.getPassword());
        assertTrue(codificador.matches("Clave123!", guardado.getPassword()));
        assertTrue(guardado.getPassword().startsWith("$2"));

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("username", username, "password", "Clave123!"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    void registroDuplicadoYPublicoNoAsignaAdmin() throws Exception {
        String username = "dup" + System.nanoTime();
        String body = "{\"username\":\"" + username + "\",\"password\":\"Clave123!\",\"nombre\":\"Cliente\"}";

        mockMvc.perform(post("/auth/registro").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/auth/registro").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());

        String intentoAdmin = "{\"username\":\"adm" + System.nanoTime() + "\",\"password\":\"Clave123!\",\"nombre\":\"X\",\"rol\":\"ROLE_ADMIN\",\"authorities\":[\"ROLE_ADMIN\"]}";
        mockMvc.perform(post("/auth/registro").contentType(MediaType.APPLICATION_JSON).content(intentoAdmin))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.authorities[0]").value("ROLE_USER"));
    }
}
