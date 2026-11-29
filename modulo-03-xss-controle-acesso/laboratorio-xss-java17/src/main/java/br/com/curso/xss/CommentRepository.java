package br.com.curso.xss;

import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Acesso a dados com consultas parametrizadas (o foco deste laboratório é XSS, não SQLi). */
@Repository
public class CommentRepository {

    private final JdbcClient jdbc;

    public CommentRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<Comment> findAll() {
        return jdbc.sql("SELECT id, nome, texto FROM comments ORDER BY id")
                .query((rs, n) -> new Comment(rs.getLong("id"), rs.getString("nome"), rs.getString("texto")))
                .list();
    }

    public void save(String nome, String texto) {
        jdbc.sql("INSERT INTO comments (nome, texto) VALUES (?, ?)").param(nome).param(texto).update();
    }

    /** Remove apenas os comentários criados durante os testes, mantendo os dois iniciais. */
    public int deleteNonSeed() {
        return jdbc.sql("DELETE FROM comments WHERE seed = FALSE").update();
    }
}
