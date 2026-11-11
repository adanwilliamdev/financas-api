package com.financas;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class FluxoFinanceiroTest {

    private static final String SENHA = "senha-segura-123";

    @Autowired
    MockMvc mvc;

    @Test
    void rotasProtegidasExigemToken() throws Exception {
        mvc.perform(get("/api/transacoes")).andExpect(status().isUnauthorized());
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
            .andExpect(jsonPath("$.despesasPorCategoria['Alimentação']").value(250.5));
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

        mvc.perform(delete("/api/transacoes/" + id).header("Authorization", "Bearer " + tokenB))
            .andExpect(status().isNotFound());
    }

    @Test
    void valorNegativoRetorna400() throws Exception {
        String token = token(registrar());
        mvc.perform(post("/api/transacoes").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json("descricao", "Erro", "valor", "-5", "data", "2026-01-10",
                    "categoria", "X", "tipo", "DESPESA")))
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
        return mvc.perform(post("/api/transacoes").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json("descricao", descricao, "valor", valor, "data", "2026-01-10",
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
