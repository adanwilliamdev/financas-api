package com.financas.transacao;

import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class TransacaoSpecs {

    private TransacaoSpecs() {
    }

    /** Sempre restringe ao usuário; os demais filtros são opcionais (null = ignora). */
    static Specification<Transacao> filtrar(Long usuarioId, LocalDate inicio, LocalDate fim,
                                            TipoTransacao tipo, String categoria) {
        return (root, query, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            ps.add(cb.equal(root.get("usuarioId"), usuarioId));
            if (inicio != null) {
                ps.add(cb.greaterThanOrEqualTo(root.<LocalDate>get("data"), inicio));
            }
            if (fim != null) {
                ps.add(cb.lessThanOrEqualTo(root.<LocalDate>get("data"), fim));
            }
            if (tipo != null) {
                ps.add(cb.equal(root.get("tipo"), tipo));
            }
            if (categoria != null) {
                ps.add(cb.equal(cb.lower(root.<String>get("categoria")), categoria.toLowerCase(Locale.ROOT)));
            }
            return cb.and(ps.toArray(new Predicate[0]));
        };
    }
}
