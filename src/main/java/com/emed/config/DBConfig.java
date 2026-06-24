package com.emed.config;

import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class DBConfig {

    private static EntityManagerFactory emf;

    public static Connection conectarJdbc() throws SQLException {
        String url = "jdbc:mysql://localhost:3306/baseemed?useSSL=false&serverTimezone=UTC";
        String usuario = "root";
        String senha = "root";
        return DriverManager.getConnection(url, usuario, senha);
    }

    public static synchronized EntityManagerFactory criarEntityManagerFactory() {
        if (emf == null) {
            emf = Persistence.createEntityManagerFactory("emedPU");
        }
        return emf;
    }

    public static synchronized void fecharEntityManagerFactory() {
        if (emf != null && emf.isOpen()) {
            emf.close();
            emf = null;
        }
    }
}
