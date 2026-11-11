package com.financas.transacao;

import com.financas.config.ApiException;
import com.financas.transacao.TransacaoDtos.Resumo;
import com.financas.transacao.TransacaoDtos.TransacaoRequest;
import com.financas.transacao.TransacaoDtos.TransacaoResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@Service
public class TransacaoService {

    private static final LocalDate DATA_MIN = LocalDate.of(1900, 1, 1);
    private static final LocalDate DATA_MAX = LocalDate.of(9999, 12, 31);

    private final TransacaoRepository repo;

    public TransacaoService(TransacaoRepository repo) {
        this.repo = repo;
    }

    @Transactional(readOnly = true)
    public List<TransacaoResponse> listar(Long usuarioId, LocalDate inicio, LocalDate fim) {
        return buscar(usuarioId, inicio, fim).stream().map(TransacaoResponse::de).toList();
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

    @Transactional(readOnly = true)
    public Resumo resumo(Long usuarioId, LocalDate inicio, LocalDate fim) {
        List<Transacao> lista = buscar(usuarioId, inicio, fim);

        BigDecimal receitas = BigDecimal.ZERO;
        BigDecimal despesas = BigDecimal.ZERO;
        Map<String, BigDecimal> porCategoria = new TreeMap<>();

        for (Transacao t : lista) {
            if (t.getTipo() == TipoTransacao.RECEITA) {
                receitas = receitas.add(t.getValor());
            } else {
                despesas = despesas.add(t.getValor());
                porCategoria.merge(t.getCategoria(), t.getValor(), BigDecimal::add);
            }
        }
        return new Resumo(receitas, despesas, receitas.subtract(despesas), lista.size(), porCategoria);
    }

    private List<Transacao> buscar(Long usuarioId, LocalDate inicio, LocalDate fim) {
        return repo.findByUsuarioIdAndDataBetweenOrderByDataDescIdDesc(
            usuarioId,
            inicio != null ? inicio : DATA_MIN,
            fim != null ? fim : DATA_MAX);
    }

    private Transacao obter(Long usuarioId, Long id) {
        return repo.findByIdAndUsuarioId(id, usuarioId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Transação não encontrada"));
    }
}
