package com.ferreteria.losmaestros.config;

import com.ferreteria.losmaestros.repository.CategoriaRepository;
import com.ferreteria.losmaestros.repository.ProductoRepository;
import com.ferreteria.losmaestros.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class DataInitializerProfileTest {

    private boolean contieneInitializer(String... perfilesActivos) {
        MockEnvironment env = new MockEnvironment();
        if (perfilesActivos.length > 0) {
            env.setActiveProfiles(perfilesActivos);
        }
        try (AnnotationConfigApplicationContext ctx = new AnnotationConfigApplicationContext()) {
            ctx.setEnvironment(env);
            ctx.getBeanFactory().registerSingleton("usuarioRepository", mock(UsuarioRepository.class));
            ctx.getBeanFactory().registerSingleton("productoRepository", mock(ProductoRepository.class));
            ctx.getBeanFactory().registerSingleton("categoriaRepository", mock(CategoriaRepository.class));
            ctx.getBeanFactory().registerSingleton("passwordEncoder", mock(PasswordEncoder.class));
            ctx.register(DataInitializer.class);
            ctx.refresh();
            return ctx.containsBeanDefinition("inicializar");
        }
    }

    @Test
    void noSeCargaSinPerfilActivo() {
        assertFalse(contieneInitializer());
    }

    @Test
    void seCargaConPerfilLocal() {
        assertTrue(contieneInitializer("local"));
    }

    @Test
    void seCargaConPerfilTest() {
        assertTrue(contieneInitializer("test"));
    }
}
