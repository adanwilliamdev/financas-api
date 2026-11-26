package com.financas.transacao;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

public final class TransacaoDtos {

    private TransacaoDtos() {
    }

    public record TransacaoRequest(
        @NotBlank @Size(max = 120) String descricao,
        @NotNull @Positive @Digits(integer = 13, fraction = 2) BigDecimal valor,
        @NotNull LocalDate data,
        @NotBlank @Size(max = 60) String categoria,
        @NotNull TipoTransacao tipo
    ) {
    }

    public record TransacaoResponse(
        Long id,
        String descricao,
        BigDecimal valor,
        LocalDate data,
        String categoria,
        TipoTransacao tipo
    ) {
        public static TransacaoResponse de(Transacao t) {
            return new TransacaoResponse(t.getId(), t.getDescricao(), t.getValor(),
                t.getData(), t.getCategoria(), t.getTipo());
        }
    }

    public record Resumo(
        BigDecimal receitas,
        BigDecimal despesas,
        BigDecimal saldo,
        long quantidade,
        Map<String, BigDecimal> despesasPorCategoria
    ) {
    }

    public record ResumoMensal(
        int mes,
        BigDecimal receitas,
        BigDecimal despesas,
        BigDecimal saldo
    ) {
    }
}
