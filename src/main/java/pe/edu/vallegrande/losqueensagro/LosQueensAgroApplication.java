package pe.edu.vallegrande.losqueensagro;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.mongodb.repository.config.EnableReactiveMongoRepositories;
import org.springframework.data.r2dbc.repository.config.EnableR2dbcRepositories;

@SpringBootApplication
@EnableReactiveMongoRepositories(basePackages = "pe.edu.vallegrande.losqueensagro.repository.mongo")
@EnableR2dbcRepositories(basePackages = "pe.edu.vallegrande.losqueensagro.repository.sql")
public class LosQueensAgroApplication {

	public static void main(String[] args) {
		SpringApplication.run(LosQueensAgroApplication.class, args);
	}

}

