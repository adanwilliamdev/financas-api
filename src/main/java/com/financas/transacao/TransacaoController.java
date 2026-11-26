package com.financas.transacao;

import com.financas.transacao.TransacaoDtos.Resumo;
import com.financas.transacao.TransacaoDtos.ResumoMensal;
import com.financas.transacao.TransacaoDtos.TransacaoRequest;
import com.financas.transacao.TransacaoDtos.TransacaoResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.Year;
import java.util.List;

@RestController
@RequestMapping("/api/transacoes")
@SecurityRequirement(name = "bearer-jwt")
public class TransacaoController {

    private final TransacaoService service;

    public TransacaoController(TransacaoService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Lista as transações do usuário, da mais recente para a mais antiga")
    public List<TransacaoResponse> listar(
        @AuthenticationPrincipal Jwt jwt,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim,
        @RequestParam(required = false) TipoTransacao tipo,
        @RequestParam(required = false) String categoria) {
        return service.listar(usuarioId(jwt), inicio, fim, tipo, categoria);
    }

    @GetMapping("/resumo")
    @Operation(summary = "Receitas, despesas, saldo e despesas por categoria no período")
    public Resumo resumo(
        @AuthenticationPrincipal Jwt jwt,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim) {
        return service.resumo(usuarioId(jwt), inicio, fim);
    }

    @GetMapping("/resumo/mensal")
    @Operation(summary = "Receitas, despesas e saldo mês a mês (padrão: ano corrente)")
    public List<ResumoMensal> resumoMensal(@AuthenticationPrincipal Jwt jwt,
                                           @RequestParam(required = false) Integer ano) {
        return service.resumoMensal(usuarioId(jwt), ano != null ? ano : Year.now().getValue());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TransacaoResponse criar(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody TransacaoRequest req) {
        return service.criar(usuarioId(jwt), req);
    }

    @PutMapping("/{id}")
    public TransacaoResponse atualizar(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                       @Valid @RequestBody TransacaoRequest req) {
        return service.atualizar(usuarioId(jwt), id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remover(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        service.remover(usuarioId(jwt), id);
    }

    private static Long usuarioId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
