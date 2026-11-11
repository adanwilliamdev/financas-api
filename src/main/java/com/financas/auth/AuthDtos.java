package com.financas.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record RegisterRequest(
        @NotBlank @Size(max = 100) String nome,
        @NotBlank @Email @Size(max = 150) String email,
        @NotBlank @Size(min = 8, max = 72, message = "deve ter entre 8 e 72 caracteres") String senha
    ) {
    }

    public record LoginRequest(
        @NotBlank @Email String email,
        @NotBlank String senha
    ) {
    }

    public record UsuarioResponse(Long id, String nome, String email) {
    }

    public record TokenResponse(String token, String tipo, long expiraEmSegundos) {
    }
}
