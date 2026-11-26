package com.financas.auth;

import com.financas.auth.AuthDtos.LoginRequest;
import com.financas.auth.AuthDtos.RegisterRequest;
import com.financas.auth.AuthDtos.TokenResponse;
import com.financas.auth.AuthDtos.UsuarioResponse;
import com.financas.config.ApiException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Locale;

@Service
public class AuthService {

    private final UsuarioRepository usuarios;
    private final PasswordEncoder encoder;
    private final TokenService tokens;

    public AuthService(UsuarioRepository usuarios, PasswordEncoder encoder, TokenService tokens) {
        this.usuarios = usuarios;
        this.encoder = encoder;
        this.tokens = tokens;
    }

    public UsuarioResponse registrar(RegisterRequest req) {
        String email = normalizar(req.email());
        if (usuarios.existsByEmail(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "E-mail já cadastrado");
        }
        try {
            Usuario u = usuarios.save(new Usuario(req.nome().trim(), email, encoder.encode(req.senha())));
            return new UsuarioResponse(u.getId(), u.getNome(), u.getEmail());
        } catch (DataIntegrityViolationException e) {
            // dois cadastros simultâneos passaram pelo existsByEmail; a constraint única decide
            throw new ApiException(HttpStatus.CONFLICT, "E-mail já cadastrado");
        }
    }

    public TokenResponse login(LoginRequest req) {
        Usuario u = usuarios.findByEmail(normalizar(req.email()))
            .filter(user -> encoder.matches(req.senha(), user.getSenhaHash()))
            .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Credenciais inválidas"));
        return new TokenResponse(tokens.gerar(u), "Bearer", tokens.expiracaoEmSegundos());
    }

    private static String normalizar(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
