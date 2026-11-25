package br.com.eifala;

import org.springframework.boot.SpringApplication;

public class TestEifalaBackendApplication {

	public static void main(String[] args) {
		SpringApplication.from(EifalaBackendApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
