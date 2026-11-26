package com.financas.transacao;

import com.financas.config.ApiException;
import com.financas.transacao.TransacaoDtos.Resumo;
import com.financas.transacao.TransacaoDtos.ResumoMensal;
import com.financas.transacao.TransacaoDtos.TransacaoRequest;
import com.financas.transacao.TransacaoDtos.TransacaoResponse;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class TransacaoService {

    private static final LocalDate DATA_MIN = LocalDate.of(1900, 1, 1);
    private static final LocalDate DATA_MAX = LocalDate.of(9999, 12, 31);
    private static final Sort ORDEM = Sort.by(Sort.Order.desc("data"), Sort.Order.desc("id"));

    private final TransacaoRepository repo;

    public TransacaoService(TransacaoRepository repo) {
        this.repo = repo;
    }

    @Transactional(readOnly = true)
    public List<TransacaoResponse> listar(Long usuarioId, LocalDate inicio, LocalDate fim,
                                          TipoTransacao tipo, String categoria) {
        validarPeriodo(inicio, fim);
        String cat = (categoria == null || categoria.isBlank()) ? null : categoria.trim();
        return repo.findAll(TransacaoSpecs.filtrar(usuarioId, inicio, fim, tipo, cat), ORDEM)
            .stream().map(TransacaoResponse::de).toList();
    }

    @Transactional
    public TransacaoResponse criar(Long usuarioId, TransacaoRequest req) {
        Transacao t = new Transacao(usuarioId, req.descricao().trim(), req.valor(),
            req.data(), req.categoria().trim(), req.tipo());
        return TransacaoResponse.de(repo.save(t));
    }

    @Transactional
    public TransacaoResponse atualizar(Long usuarioId, Long id, TransacaoRequest req) {
        Transacao t = obter(usuarioId, id);
        t.atualizar(req.descricao().trim(), req.valor(), req.data(), req.categoria().trim(), req.tipo());
        return TransacaoResponse.de(t);
    }

    @Transactional
    public void remover(Long usuarioId, Long id) {
        repo.delete(obter(usuarioId, id));
    }

    /** Totais calculados no banco: não carrega as transações em memória. */
    @Transactional(readOnly = true)
    public Resumo resumo(Long usuarioId, LocalDate inicio, LocalDate fim) {
        validarPeriodo(inicio, fim);
        LocalDate de = inicio != null ? inicio : DATA_MIN;
        LocalDate ate = fim != null ? fim : DATA_MAX;

        BigDecimal receitas = BigDecimal.ZERO;
        BigDecimal despesas = BigDecimal.ZERO;
        long quantidade = 0;
        for (Object[] linha : repo.totaisPorTipo(usuarioId, de, ate)) {
            BigDecimal total = (BigDecimal) linha[1];
            quantidade += (Long) linha[2];
            if (linha[0] == TipoTransacao.RECEITA) {
                receitas = total;
            } else {
                despesas = total;
            }
        }

        Map<String, BigDecimal> porCategoria = new LinkedHashMap<>();
        for (Object[] linha : repo.totaisPorCategoria(usuarioId, TipoTransacao.DESPESA, de, ate)) {
            porCategoria.put((String) linha[0], (BigDecimal) linha[1]);
        }
        return new Resumo(receitas, despesas, receitas.subtract(despesas), quantidade, porCategoria);
    }

    /** Receitas, despesas e saldo de cada um dos 12 meses do ano (meses sem lançamentos vêm zerados). */
    @Transactional(readOnly = true)
    public List<ResumoMensal> resumoMensal(Long usuarioId, int ano) {
        if (ano < 1900 || ano > 9999) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "'ano' deve estar entre 1900 e 9999");
        }
        BigDecimal[] receitas = zeros();
        BigDecimal[] despesas = zeros();
        for (Object[] linha : repo.totaisMensais(usuarioId, LocalDate.of(ano, 1, 1), LocalDate.of(ano, 12, 31))) {
            int indice = ((Number) linha[0]).intValue() - 1;
            BigDecimal total = (BigDecimal) linha[2];
            if (linha[1] == TipoTransacao.RECEITA) {
                receitas[indice] = total;
            } else {
                despesas[indice] = total;
            }
        }
        List<ResumoMensal> meses = new ArrayList<>(12);
        for (int i = 0; i < 12; i++) {
            meses.add(new ResumoMensal(i + 1, receitas[i], despesas[i], receitas[i].subtract(despesas[i])));
        }
        return meses;
    }

    private static BigDecimal[] zeros() {
        BigDecimal[] v = new BigDecimal[12];
        java.util.Arrays.fill(v, BigDecimal.ZERO);
        return v;
    }

    private static void validarPeriodo(LocalDate inicio, LocalDate fim) {
        if (inicio != null && fim != null && inicio.isAfter(fim)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "'inicio' deve ser anterior ou igual a 'fim'");
        }
    }

    private Transacao obter(Long usuarioId, Long id) {
        return repo.findByIdAndUsuarioId(id, usuarioId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Transação não encontrada"));
    }
}
