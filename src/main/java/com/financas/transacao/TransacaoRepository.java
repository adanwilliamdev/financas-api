package com.financas.transacao;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface TransacaoRepository
    extends JpaRepository<Transacao, Long>, JpaSpecificationExecutor<Transacao> {

    Optional<Transacao> findByIdAndUsuarioId(Long id, Long usuarioId);

    /** Linhas: [TipoTransacao, BigDecimal total, Long quantidade]. */
    @Query("""
        select t.tipo, sum(t.valor), count(t)
        from Transacao t
        where t.usuarioId = :usuarioId and t.data between :inicio and :fim
        group by t.tipo
        """)
    List<Object[]> totaisPorTipo(@Param("usuarioId") Long usuarioId,
                                 @Param("inicio") LocalDate inicio,
                                 @Param("fim") LocalDate fim);

    /** Linhas: [String categoria, BigDecimal total]. */
    @Query("""
        select t.categoria, sum(t.valor)
        from Transacao t
        where t.usuarioId = :usuarioId and t.tipo = :tipo and t.data between :inicio and :fim
        group by t.categoria
        order by t.categoria
        """)
    List<Object[]> totaisPorCategoria(@Param("usuarioId") Long usuarioId,
                                      @Param("tipo") TipoTransacao tipo,
                                      @Param("inicio") LocalDate inicio,
                                      @Param("fim") LocalDate fim);

    /** Linhas: [Integer mês, TipoTransacao, BigDecimal total]. O período deve caber em um único ano. */
    @Query("""
        select month(t.data), t.tipo, sum(t.valor)
        from Transacao t
        where t.usuarioId = :usuarioId and t.data between :inicio and :fim
        group by month(t.data), t.tipo
        """)
    List<Object[]> totaisMensais(@Param("usuarioId") Long usuarioId,
                                 @Param("inicio") LocalDate inicio,
                                 @Param("fim") LocalDate fim);
}
