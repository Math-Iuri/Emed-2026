package com.emed.util;

import org.mindrot.jbcrypt.BCrypt;

public class SenhaUtil {

    private static final String PEPPER = "SISTEMA_EMED";

    public static String gerarHash(String senhaPlana) {
        String combinado = senhaPlana + PEPPER;
        String salt = BCrypt.gensalt(12);
        return BCrypt.hashpw(combinado, salt);
    }

    public static boolean verificarSenha(String senhaPlana, String hashArmazenado) {
        String combinado = senhaPlana + PEPPER;
        return BCrypt.checkpw(combinado, hashArmazenado);
    }
}
