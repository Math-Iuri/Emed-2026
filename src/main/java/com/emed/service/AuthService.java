package com.emed.service;

import com.emed.config.DBConfig;
import com.emed.dao.UsuarioDAO;
import com.emed.model.TipoUsuario;
import com.emed.model.Usuario;
import com.emed.util.SenhaUtil;
import jakarta.persistence.EntityManagerFactory;

public class AuthService {

    private final UsuarioService usuarioService;
    private final UsuarioDAO usuarioDAO;
    private static final String DEFAULT_ADMIN_EMAIL = "admin@emed";
    private static final String DEFAULT_ADMIN_SENHA = "sistemaemed";

    public AuthService() {
        this(DBConfig.criarEntityManagerFactory());
    }

    public AuthService(EntityManagerFactory emf) {
        this.usuarioService = new UsuarioService(emf);
        this.usuarioDAO = new UsuarioDAO(emf);
    }

    public Usuario autenticar(String email, String senha) {
        Usuario u = usuarioService.buscarPorEmail(email);
        if (u == null) return null;
        if (!Boolean.TRUE.equals(u.getAtivo())) return null;
        if (SenhaUtil.verificarSenha(senha, u.getSenhaHash())) {
            return u;
        }
        return null;
    }

    public boolean trocarSenhaPrimeiroAcesso(Usuario usuario, String novaSenha) {
        if (usuario == null) return false;
        usuario.setSenhaHash(SenhaUtil.gerarHash(novaSenha));
        usuario.setPrimeiroAcesso(Boolean.FALSE);
        usuarioService.atualizarUsuario(usuario);
        return true;
    }

    public boolean trocarSenha(Usuario usuario, String senhaAtual, String novaSenha) {
        if (usuario == null) return false;
        if (!SenhaUtil.verificarSenha(senhaAtual, usuario.getSenhaHash())) return false;
        usuario.setSenhaHash(SenhaUtil.gerarHash(novaSenha));
        usuarioService.atualizarUsuario(usuario);
        return true;
    }

    public Usuario criarAdminSeNaoExistir(String emailAdmin, String senhaInicial) {
        String email = (emailAdmin == null || emailAdmin.trim().isEmpty()) ? DEFAULT_ADMIN_EMAIL : emailAdmin.trim();
        String senha = (senhaInicial == null || senhaInicial.trim().isEmpty()) ? DEFAULT_ADMIN_SENHA : senhaInicial;
        Usuario existente = usuarioService.buscarPorEmail(email);
        if (existente != null) return existente;

        Usuario admin = new Usuario();
        admin.setEmail(email);
        admin.setTipoUsuario(TipoUsuario.PROPRIETARIO);
        admin.setAtivo(Boolean.TRUE);
        return usuarioService.criarUsuario(admin, senha);
    }

    public Usuario criarAdminSeNaoExistir() {
        return criarAdminSeNaoExistir(DEFAULT_ADMIN_EMAIL, DEFAULT_ADMIN_SENHA);
    }
}
