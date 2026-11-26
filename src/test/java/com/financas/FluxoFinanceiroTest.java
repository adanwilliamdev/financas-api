package com.financas;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class FluxoFinanceiroTest {

    private static final String SENHA = "senha-segura-123";
    private static final String DATA_PADRAO = "2026-01-10";

    @Autowired
    MockMvc mvc;

    @Autowired
    JwtEncoder jwtEncoder;

    // --- autenticação ---

    @Test
    void rotasProtegidasExigemToken() throws Exception {
        mvc.perform(get("/api/transacoes")).andExpect(status().isUnauthorized());
    }

    @Test
    void tokenMalformadoRetorna401() throws Exception {
        mvc.perform(get("/api/transacoes").header("Authorization", "Bearer abc.def.ghi"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void tokenDeOutroEmissorRetorna401() throws Exception {
        Instant agora = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
            .issuer("outro-sistema")
            .issuedAt(agora)
            .expiresAt(agora.plusSeconds(300))
            .subject("1")
            .build();
        String tokenForjado = jwtEncoder
            .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
            .getTokenValue();

        mvc.perform(get("/api/transacoes").header("Authorization", "Bearer " + tokenForjado))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void loginComSenhaErradaRetorna401() throws Exception {
        String email = registrar();
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json("email", email, "senha", "outra-senha-qualquer")))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void emailDuplicadoRetorna409() throws Exception {
        String email = registrar();
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(json("nome", "Fulano", "email", email, "senha", SENHA)))
            .andExpect(status().isConflict());
    }

    // --- transações ---

    @Test
    void cadastraTransacoesECalculaResumo() throws Exception {
        String token = token(registrar());

        criarTransacao(token, "Salário", "1000.00", "RECEITA", "Salário");
        criarTransacao(token, "Mercado", "250.50", "DESPESA", "Alimentação");

        mvc.perform(get("/api/transacoes").header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2));

        mvc.perform(get("/api/transacoes/resumo").header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.receitas").value(1000.0))
            .andExpect(jsonPath("$.despesas").value(250.5))
            .andExpect(jsonPath("$.saldo").value(749.5))
            .andExpect(jsonPath("$.quantidade").value(2))
            .andExpect(jsonPath("$.despesasPorCategoria['Alimentação']").value(250.5));
    }

    @Test
    void resumoSemTransacoesVemZerado() throws Exception {
        String token = token(registrar());

        mvc.perform(get("/api/transacoes/resumo").header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.receitas").value(0))
            .andExpect(jsonPath("$.despesas").value(0))
            .andExpect(jsonPath("$.saldo").value(0))
            .andExpect(jsonPath("$.quantidade").value(0));
    }

    @Test
    void resumoRespeitaOPeriodo() throws Exception {
        String token = token(registrar());
        criarTransacao(token, "Janeiro", "100.00", "RECEITA", "Salário", "2026-01-15");
        criarTransacao(token, "Fevereiro", "300.00", "RECEITA", "Salário", "2026-02-15");

        mvc.perform(get("/api/transacoes/resumo").header("Authorization", "Bearer " + token)
                .param("inicio", "2026-02-01").param("fim", "2026-02-28"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.receitas").value(300.0))
            .andExpect(jsonPath("$.quantidade").value(1));
    }

    @Test
    void resumoMensalAgrupaPorMesEIgnoraOutrosAnos() throws Exception {
        String token = token(registrar());
        criarTransacao(token, "Salário jan", "1000.00", "RECEITA", "Salário", "2026-01-05");
        criarTransacao(token, "Aluguel jan", "200.00", "DESPESA", "Moradia", "2026-01-20");
        criarTransacao(token, "Luz mar", "50.00", "DESPESA", "Moradia", "2026-03-10");
        criarTransacao(token, "Ano passado", "999.00", "RECEITA", "Salário", "2025-12-31");

        mvc.perform(get("/api/transacoes/resumo/mensal").header("Authorization", "Bearer " + token)
                .param("ano", "2026"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(12))
            .andExpect(jsonPath("$[0].mes").value(1))
            .andExpect(jsonPath("$[0].receitas").value(1000.0))
            .andExpect(jsonPath("$[0].despesas").value(200.0))
            .andExpect(jsonPath("$[0].saldo").value(800.0))
            .andExpect(jsonPath("$[1].saldo").value(0))
            .andExpect(jsonPath("$[2].despesas").value(50.0))
            .andExpect(jsonPath("$[2].saldo").value(-50.0))
            .andExpect(jsonPath("$[11].receitas").value(0));
    }

    @Test
    void resumoMensalComAnoInvalidoRetorna400() throws Exception {
        String token = token(registrar());
        mvc.perform(get("/api/transacoes/resumo/mensal").header("Authorization", "Bearer " + token)
                .param("ano", "12345"))
            .andExpect(status().isBadRequest());
    }

    @Test
    void filtraPorTipoECategoria() throws Exception {
        String token = token(registrar());
        criarTransacao(token, "Salário", "1000.00", "RECEITA", "Salário");
        criarTransacao(token, "Mercado", "100.00", "DESPESA", "Alimentação");
        criarTransacao(token, "Restaurante", "60.00", "DESPESA", "Alimentação");
        criarTransacao(token, "Ônibus", "20.00", "DESPESA", "Transporte");

        mvc.perform(get("/api/transacoes").header("Authorization", "Bearer " + token)
                .param("tipo", "DESPESA"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(3));

        mvc.perform(get("/api/transacoes").header("Authorization", "Bearer " + token)
                .param("categoria", "alimentação"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2));

        mvc.perform(get("/api/transacoes").header("Authorization", "Bearer " + token)
                .param("tipo", "RECEITA").param("categoria", "Alimentação"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void atualizaTransacao() throws Exception {
        String token = token(registrar());
        String criada = criarTransacao(token, "Mercado", "100.00", "DESPESA", "Alimentação");
        int id = JsonPath.read(criada, "$.id");

        mvc.perform(put("/api/transacoes/" + id).header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json("descricao", "Feira", "valor", "80.00", "data", DATA_PADRAO,
                    "categoria", "Alimentação", "tipo", "DESPESA")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.descricao").value("Feira"))
            .andExpect(jsonPath("$.valor").value(80.0));

        mvc.perform(get("/api/transacoes/resumo").header("Authorization", "Bearer " + token))
            .andExpect(jsonPath("$.despesas").value(80.0));
    }

    @Test
    void usuarioNaoVeNemApagaTransacaoDeOutro() throws Exception {
        String tokenA = token(registrar());
        String tokenB = token(registrar());

        String resposta = criarTransacao(tokenA, "Aluguel", "800.00", "DESPESA", "Moradia");
        int id = JsonPath.read(resposta, "$.id");

        mvc.perform(get("/api/transacoes").header("Authorization", "Bearer " + tokenB))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));

        mvc.perform(get("/api/transacoes/resumo").header("Authorization", "Bearer " + tokenB))
            .andExpect(jsonPath("$.despesas").value(0));

        mvc.perform(delete("/api/transacoes/" + id).header("Authorization", "Bearer " + tokenB))
            .andExpect(status().isNotFound());
    }

    // --- validações ---

    @Test
    void valorNegativoRetorna400() throws Exception {
        String token = token(registrar());
        mvc.perform(post("/api/transacoes").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json("descricao", "Erro", "valor", "-5", "data", "2026-01-10",
                    "categoria", "X", "tipo", "DESPESA")))
            .andExpect(status().isBadRequest());
    }

    @Test
    void periodoInvertidoRetorna400() throws Exception {
        String token = token(registrar());
        mvc.perform(get("/api/transacoes").header("Authorization", "Bearer " + token)
                .param("inicio", "2026-02-01").param("fim", "2026-01-01"))
            .andExpect(status().isBadRequest());
    }

    @Test
    void parametroInvalidoRetorna400ComMensagem() throws Exception {
        String token = token(registrar());
        mvc.perform(get("/api/transacoes").header("Authorization", "Bearer " + token)
                .param("tipo", "QUALQUER"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.erro").value("Parâmetro inválido: tipo"));

        mvc.perform(get("/api/transacoes").header("Authorization", "Bearer " + token)
                .param("inicio", "ontem"))
            .andExpect(status().isBadRequest());
    }

    // --- helpers ---

    private String registrar() throws Exception {
        String email = "user-" + UUID.randomUUID() + "@teste.com";
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(json("nome", "Fulano", "email", email, "senha", SENHA)))
            .andExpect(status().isCreated());
        return email;
    }

    private String token(String email) throws Exception {
        String corpo = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json("email", email, "senha", SENHA)))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        return JsonPath.read(corpo, "$.token");
    }

    private String criarTransacao(String token, String descricao, String valor, String tipo, String categoria)
        throws Exception {
        return criarTransacao(token, descricao, valor, tipo, categoria, DATA_PADRAO);
    }

    private String criarTransacao(String token, String descricao, String valor, String tipo, String categoria,
                                  String data) throws Exception {
        return mvc.perform(post("/api/transacoes").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json("descricao", descricao, "valor", valor, "data", data,
                    "categoria", categoria, "tipo", tipo)))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
    }

    /** Monta JSON simples; valores que parecem número ficam sem aspas. */
    private static String json(String... pares) {
        StringBuilder sb = new StringBuilder("{");
        for (int i = 0; i < pares.length; i += 2) {
            if (i > 0) {
                sb.append(',');
            }
            String v = pares[i + 1];
            boolean numero = v.matches("-?\\d+(\\.\\d+)?");
            sb.append('"').append(pares[i]).append("\":")
              .append(numero ? v : "\"" + v + "\"");
        }
        return sb.append('}').toString();
    }
}
