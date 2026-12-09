package com.ferreteria.losmaestros.service;

import com.ferreteria.losmaestros.domain.Usuario;
import com.ferreteria.losmaestros.dto.LoginResponse;
import com.ferreteria.losmaestros.dto.RegistroRequest;
import com.ferreteria.losmaestros.dto.UsuarioDTO;
import com.ferreteria.losmaestros.exception.BadRequestException;
import com.ferreteria.losmaestros.repository.UsuarioRepository;
import com.ferreteria.losmaestros.security.JwtService;
import java.util.List;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class UsuarioService {

    private final UsuarioRepository usuarios;
    private final PasswordEncoder codificador;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public UsuarioService(UsuarioRepository usuarios, PasswordEncoder codificador,
                          AuthenticationManager authenticationManager, JwtService jwtService) {
        this.usuarios = usuarios;
        this.codificador = codificador;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    public LoginResponse registrar(RegistroRequest request) {
        if (request == null) {
            throw new BadRequestException("La solicitud de registro es obligatoria.");
        }
        String username = request.username() == null ? "" : request.username().trim();
        String nombre = request.nombre() == null ? "" : request.nombre().trim();
        String password = request.password() == null ? "" : request.password();

        if (username.isBlank()) throw new BadRequestException("El nombre de usuario es obligatorio.");
        if (username.length() < 3 || username.length() > 80) throw new BadRequestException("El nombre de usuario debe tener entre 3 y 80 caracteres.");
        if (password.isBlank()) throw new BadRequestException("La contraseña es obligatoria.");
        if (password.length() < 6 || password.length() > 100) throw new BadRequestException("La contraseña debe tener entre 6 y 100 caracteres.");
        if (nombre.isBlank()) throw new BadRequestException("El nombre es obligatorio.");

        if (usuarios.findByUsername(username).isPresent()) {
            throw new BadRequestException("Ya existe un usuario con ese nombre de usuario.");
        }

        Usuario usuario = new Usuario();
        usuario.setUsername(username);
        usuario.setPassword(codificador.encode(password));
        usuario.setNombre(nombre);
        usuario.setRol("ROLE_USER");
        usuario.setActivo(true);
        usuarios.save(usuario);

        Authentication autenticacion = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(username, password)
        );
        List<String> authorities = autenticacion.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .toList();
        return new LoginResponse(jwtService.generarToken(autenticacion), usuario.getUsername(), usuario.getNombre(), authorities);
    }

    @Transactional(readOnly = true)
    public UsuarioDTO buscarDtoPorUsername(String username) {
        Usuario usuario = usuarios.findByUsername(username).orElse(null);
        if (usuario == null) {
            return new UsuarioDTO(username, username, List.of());
        }
        return new UsuarioDTO(usuario.getUsername(), usuario.getNombre(), List.of(usuario.getRol()));
    }

    @Transactional(readOnly = true)
    public List<UsuarioDTO> listar() {
        return usuarios.findAll().stream()
                .map(u -> new UsuarioDTO(u.getUsername(), u.getNombre(), List.of(u.getRol())))
                .toList();
    }
}
