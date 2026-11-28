package br.com.curso.xss;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Laboratório de XSS.
 *
 * <p>ATENÇÃO: as rotas /vulneravel/** são <b>propositalmente vulneráveis</b>. Execute somente
 * localmente, para estudo. Nunca publique em rede/Internet.
 */
@SpringBootApplication
public class XssLabApplication {

    public static void main(String[] args) {
        SpringApplication.run(XssLabApplication.class, args);
    }
}
