package br.com.papagaio;

import org.springframework.boot.LazyInitializationExcludeFilter;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.flyway.autoconfigure.FlywayMigrationInitializer;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class PapagaioApplication {
    public static void main(String[] args) {
        SpringApplication.run(PapagaioApplication.class, args);
    }

    /**
     * Em produção a inicialização é sob demanda, mas a migração vem antes de a porta abrir. Assim uma versão que não
     * alcança o banco nunca substitui a que está no ar.
     */
    @Bean
    static LazyInitializationExcludeFilter migrateBeforeOpeningThePort() {
        return LazyInitializationExcludeFilter.forBeanTypes(FlywayMigrationInitializer.class);
    }
}
