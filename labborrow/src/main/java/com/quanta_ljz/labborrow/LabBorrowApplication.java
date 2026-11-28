package com.quanta_ljz.labborrow;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.quanta_ljz.labborrow.mapper")
public class LabBorrowApplication {

	public static void main(String[] args) {
		SpringApplication.run(LabBorrowApplication.class, args);
	}

}
