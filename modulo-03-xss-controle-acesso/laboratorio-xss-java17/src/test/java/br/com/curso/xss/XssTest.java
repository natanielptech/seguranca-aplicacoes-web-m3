package br.com.curso.xss;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/** Prova automatizada: o mesmo payload vira código na versão vulnerável e texto na segura. */
@SpringBootTest
@AutoConfigureMockMvc
class XssTest {

    static final String IMG = "<img src=x onerror=alert(document.domain)>";

    @Autowired
    MockMvc mvc;

    @Autowired
    CommentRepository comments;

    @AfterEach
    void limpar() {
        comments.deleteNonSeed();
    }

    @Nested
    @DisplayName("XSS refletido (/busca)")
    class Refletido {
        @Test
        @DisplayName("vulnerável: o payload volta como HTML cru")
        void vulneravel() throws Exception {
            mvc.perform(get("/vulneravel/busca").param("q", IMG))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString(IMG)));
        }

        @Test
        @DisplayName("segura: o payload volta codificado (&lt;img ...) e não existe tag <img>")
        void segura() throws Exception {
            mvc.perform(get("/seguro/busca").param("q", IMG))
                    .andExpect(content().string(containsString("&lt;img src=x onerror=")))
                    .andExpect(content().string(not(containsString("<img src=x"))));
        }

        @Test
        @DisplayName("segura: uso legítimo continua funcionando")
        void legitimo() throws Exception {
            mvc.perform(get("/seguro/busca").param("q", "camiseta"))
                    .andExpect(content().string(containsString("camiseta")));
        }

        @Test
        @DisplayName("rotas seguras enviam Content-Security-Policy; as vulneráveis não")
        void csp() throws Exception {
            mvc.perform(get("/seguro/busca").param("q", "x"))
                    .andExpect(header().string("Content-Security-Policy", containsString("script-src 'self'")));
            mvc.perform(get("/vulneravel/busca").param("q", "x"))
                    .andExpect(header().doesNotExist("Content-Security-Policy"));
        }

        @Test
        @DisplayName("CSP opcional na rota vulnerável (defesa em camadas)")
        void cspOpcional() throws Exception {
            mvc.perform(get("/vulneravel/busca").param("q", "x").param("csp", "true"))
                    .andExpect(header().string("Content-Security-Policy", containsString("script-src 'self'")));
        }
    }

    @Nested
    @DisplayName("Blacklist ingênua não é correção")
    class Blacklist {
        @Test
        @DisplayName("<script> aninhado reconstrói a tag depois do filtro")
        void aninhado() throws Exception {
            mvc.perform(get("/vulneravel/busca-filtrada").param("q", "<scr<script>ipt>alert(1)</scr</script>ipt>"))
                    .andExpect(content().string(containsString("<script>alert(1)</script>")));
        }

        @Test
        @DisplayName("onerror nem usa a palavra script")
        void onerror() throws Exception {
            mvc.perform(get("/vulneravel/busca-filtrada").param("q", IMG))
                    .andExpect(content().string(containsString(IMG)));
        }
    }

    @Nested
    @DisplayName("XSS armazenado (/comentarios)")
    class Armazenado {
        @Test
        @DisplayName("o MESMO comentário malicioso executa na vulnerável e vira texto na segura")
        void mesmoDadoDuasSaidas() throws Exception {
            mvc.perform(post("/comentarios").param("nome", "Atacante").param("texto", IMG))
                    .andExpect(status().isCreated());

            mvc.perform(get("/vulneravel/comentarios"))
                    .andExpect(content().string(containsString(IMG)));
            mvc.perform(get("/seguro/comentarios"))
                    .andExpect(content().string(containsString("&lt;img src=x")))
                    .andExpect(content().string(not(containsString("<img src=x"))));
        }

        @Test
        @DisplayName("limpar remove só os comentários de teste")
        void limpar() throws Exception {
            mvc.perform(post("/comentarios").param("nome", "x").param("texto", "y"));
            mvc.perform(post("/comentarios/limpar")).andExpect(status().isOk());
            mvc.perform(get("/seguro/comentarios"))
                    .andExpect(content().string(containsString("Gostei muito do produto!")));
        }
    }

    @Nested
    @DisplayName("Contexto: atributo HTML (/perfil)")
    class Atributo {
        static final String PAYLOAD = "\" autofocus onfocus=\"alert(1)";

        @Test
        @DisplayName("vulnerável: a aspa fecha o atributo e injeta onfocus")
        void vulneravel() throws Exception {
            mvc.perform(get("/vulneravel/perfil").param("nome", PAYLOAD))
                    .andExpect(content().string(containsString("value=\"\" autofocus onfocus=\"alert(1)\"")));
        }

        @Test
        @DisplayName("segura: a aspa é codificada (&quot;) e o atributo não é quebrado")
        void segura() throws Exception {
            mvc.perform(get("/seguro/perfil").param("nome", PAYLOAD))
                    .andExpect(content().string(containsString("&quot;")))
                    .andExpect(content().string(not(containsString("\" autofocus onfocus="))));
        }
    }

    @Nested
    @DisplayName("Contexto: URL (/link)")
    class Url {
        @Test
        @DisplayName("vulnerável: javascript: vai para o href")
        void vulneravel() throws Exception {
            mvc.perform(get("/vulneravel/link").param("url", "javascript:alert(1)"))
                    .andExpect(content().string(containsString("href=\"javascript:alert(1)\"")));
        }

        @Test
        @DisplayName("segura: javascript: é recusado, https: é aceito")
        void segura() throws Exception {
            mvc.perform(get("/seguro/link").param("url", "javascript:alert(1)"))
                    .andExpect(content().string(not(containsString("href=\"javascript:"))))
                    .andExpect(content().string(containsString("URL recusada")));
            mvc.perform(get("/seguro/link").param("url", "https://exemplo.com"))
                    .andExpect(content().string(containsString("href=\"https://exemplo.com\"")));
        }

        @Test
        @DisplayName("esquema com maiúsculas/espaços também é recusado")
        void variacoes() throws Exception {
            mvc.perform(get("/seguro/link").param("url", "  JaVaScRiPt:alert(1)"))
                    .andExpect(content().string(not(containsString("href=\"  JaVa"))))
                    .andExpect(content().string(containsString("URL recusada")));
        }
    }

    @Nested
    @DisplayName("HTML do usuário: sanitização (/rico)")
    class Rico {
        static final String HTML = "<b>negrito</b><script>alert(1)</script><img src=x onerror=alert(1)>";

        @Test
        @DisplayName("vulnerável: script e onerror passam")
        void vulneravel() throws Exception {
            mvc.perform(get("/vulneravel/rico").param("html", HTML))
                    .andExpect(content().string(containsString("<script>alert(1)</script>")));
        }

        @Test
        @DisplayName("segura: mantém <b>, remove <script> e onerror")
        void segura() throws Exception {
            mvc.perform(get("/seguro/rico").param("html", HTML))
                    .andExpect(content().string(containsString("<b>negrito</b>")))
                    .andExpect(content().string(not(containsString("<script>alert"))))
                    .andExpect(content().string(not(containsString("onerror"))));
        }
    }

    @Nested
    @DisplayName("Cookies e HttpOnly")
    class Cookies {
        @Test
        @DisplayName("um cookie é HttpOnly e o outro não")
        void flags() throws Exception {
            var headers = mvc.perform(post("/api/cookies/definir")).andExpect(status().isOk())
                    .andReturn().getResponse().getHeaders("Set-Cookie");
            org.junit.jupiter.api.Assertions.assertEquals(2, headers.size());
            org.junit.jupiter.api.Assertions.assertTrue(headers.stream()
                    .anyMatch(h -> h.startsWith("sessao_com_httponly=") && h.contains("HttpOnly")));
            org.junit.jupiter.api.Assertions.assertTrue(headers.stream()
                    .anyMatch(h -> h.startsWith("sessao_sem_httponly=") && !h.contains("HttpOnly")));
        }
    }
}
