package br.com.curso.xss;

import org.owasp.html.PolicyFactory;
import org.owasp.html.Sanitizers;
import jakarta.servlet.http.HttpServletResponse;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

/**
 * Todas as rotas existem em duas versões:
 * <ul>
 *   <li>/vulneravel/... → ❌ o dado entra no HTML sem codificação (th:utext, concatenação)</li>
 *   <li>/seguro/...     → ✅ codificação de saída (th:text), validação e CSP</li>
 * </ul>
 * A diferença entre as versões está nos TEMPLATES (templates/vulneravel e templates/seguro).
 */
@Controller
public class XssController {

    private static final int MAX = 500;
    /** Sanitização por allowlist: só formatação básica e links http/https. */
    private static final PolicyFactory SANITIZER = Sanitizers.FORMATTING.and(Sanitizers.LINKS);

    private final CommentRepository comments;

    public XssController(CommentRepository comments) {
        this.comments = comments;
    }

    // ---------------------------------------------------------------- 1) XSS REFLETIDO

    @GetMapping("/vulneravel/busca")
    public String buscaVulneravel(@RequestParam(defaultValue = "") String q,
                                  @RequestParam(defaultValue = "false") boolean csp,
                                  HttpServletResponse response, Model model) {
        if (csp) {
            // Demonstra que a CSP segura o ataque mesmo com o código ainda vulnerável.
            response.setHeader("Content-Security-Policy", WebConfig.CSP);
        }
        model.addAttribute("q", q);
        return "vulneravel/busca";
    }

    @GetMapping("/seguro/busca")
    public String buscaSegura(@RequestParam(defaultValue = "") String q, Model model) {
        model.addAttribute("q", q.length() > MAX ? q.substring(0, MAX) : q);
        return "seguro/busca";
    }

    // ------------------------------------------- "CORREÇÃO" FALHA: blacklist ingênua

    @GetMapping("/vulneravel/busca-filtrada")
    public String buscaFiltrada(@RequestParam(defaultValue = "") String q, Model model) {
        // ❌ Remove a palavra "<script>" uma única vez e acha que resolveu.
        model.addAttribute("q", q.replace("<script>", "").replace("</script>", ""));
        return "vulneravel/busca";
    }

    // --------------------------------------------------------------- 2) XSS ARMAZENADO

    @GetMapping("/vulneravel/comentarios")
    public String comentariosVulneravel(Model model) {
        model.addAttribute("comentarios", comments.findAll());
        return "vulneravel/comentarios";
    }

    @GetMapping("/seguro/comentarios")
    public String comentariosSeguro(Model model) {
        model.addAttribute("comentarios", comments.findAll());
        return "seguro/comentarios";
    }

    /** Grava o comentário SEM alterar o conteúdo: o problema (e a correção) está na SAÍDA. */
    @PostMapping("/comentarios")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> salvar(@RequestParam String nome, @RequestParam String texto) {
        if (nome.isBlank() || texto.isBlank() || nome.length() > 100 || texto.length() > 1000) {
            return ResponseEntity.badRequest().body(Map.of("mensagem", "Requisição inválida"));
        }
        comments.save(nome, texto);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("mensagem", "Comentário salvo"));
    }

    @PostMapping("/comentarios/limpar")
    @ResponseBody
    public Map<String, Object> limpar() {
        return Map.of("removidos", comments.deleteNonSeed());
    }

    // --------------------------------------------------- 3) CONTEXTO: ATRIBUTO HTML

    @GetMapping("/vulneravel/perfil")
    public String perfilVulneravel(@RequestParam(defaultValue = "") String nome, Model model) {
        model.addAttribute("nome", nome);
        return "vulneravel/perfil";
    }

    @GetMapping("/seguro/perfil")
    public String perfilSeguro(@RequestParam(defaultValue = "") String nome, Model model) {
        model.addAttribute("nome", nome);
        return "seguro/perfil";
    }

    // ----------------------------------------------- 4) CONTEXTO: URL (href javascript:)

    @GetMapping("/vulneravel/link")
    public String linkVulneravel(@RequestParam(defaultValue = "") String url, Model model) {
        model.addAttribute("url", url); // ❌ mesmo escapado, "javascript:..." executa ao clicar
        return "vulneravel/link";
    }

    @GetMapping("/seguro/link")
    public String linkSeguro(@RequestParam(defaultValue = "") String url, Model model) {
        boolean ok = urlSegura(url);
        model.addAttribute("url", ok ? url : "");
        model.addAttribute("recusada", !ok && !url.isBlank());
        model.addAttribute("original", url);
        return "seguro/link";
    }

    /** Allowlist de esquemas: só http e https. */
    static boolean urlSegura(String url) {
        try {
            String scheme = URI.create(url.trim()).getScheme();
            return "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    // ------------------------------------------------ 5) HTML DO USUÁRIO: SANITIZAÇÃO

    @GetMapping("/vulneravel/rico")
    public String ricoVulneravel(@RequestParam(defaultValue = "") String html, Model model) {
        model.addAttribute("html", html);
        return "vulneravel/rico";
    }

    @GetMapping("/seguro/rico")
    public String ricoSeguro(@RequestParam(defaultValue = "") String html, Model model) {
        model.addAttribute("html", SANITIZER.sanitize(html)); // ✅ allowlist: remove script/eventos
        return "seguro/rico";
    }

    // ------------------------------------------------------------- 6) COOKIES / HttpOnly

    /** Define dois cookies: um legível por JavaScript e outro com HttpOnly. */
    @PostMapping("/api/cookies/definir")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> definirCookies() {
        ResponseCookie visivel = ResponseCookie.from("sessao_sem_httponly", "token-fake-123")
                .path("/").httpOnly(false).sameSite("Lax").build();
        ResponseCookie protegido = ResponseCookie.from("sessao_com_httponly", "token-fake-456")
                .path("/").httpOnly(true).sameSite("Lax").build();

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("definidos", List.of(
                Map.of("nome", "sessao_sem_httponly", "httpOnly", false),
                Map.of("nome", "sessao_com_httponly", "httpOnly", true)));
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, visivel.toString())
                .header(HttpHeaders.SET_COOKIE, protegido.toString())
                .body(body);
    }

    /** O servidor enxerga TODOS os cookies, inclusive os HttpOnly (o JavaScript não). */
    @GetMapping("/api/cookies/servidor")
    @ResponseBody
    public Map<String, Object> cookiesVistosPeloServidor(
            @org.springframework.web.bind.annotation.CookieValue(value = "sessao_sem_httponly", required = false) String a,
            @org.springframework.web.bind.annotation.CookieValue(value = "sessao_com_httponly", required = false) String b) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("sessao_sem_httponly", a);
        m.put("sessao_com_httponly", b);
        return m;
    }
}
