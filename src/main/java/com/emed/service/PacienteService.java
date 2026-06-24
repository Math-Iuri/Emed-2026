package com.emed.service;

import com.emed.config.DBConfig;
import com.emed.dao.PacienteDAO;
import com.emed.model.Paciente;
import jakarta.persistence.EntityManagerFactory;

import java.util.List;

public class PacienteService {

    private final PacienteDAO pacienteDAO;

    public PacienteService() {
        EntityManagerFactory emf = DBConfig.criarEntityManagerFactory();
        this.pacienteDAO = new PacienteDAO(emf);
    }

    public Paciente salvar(Paciente p) {
        if (p == null) throw new IllegalArgumentException("Paciente inválido.");
        if (p.getNome() == null || p.getNome().trim().isEmpty()) throw new IllegalArgumentException("Nome é obrigatório.");
        return pacienteDAO.salvar(p);
    }

    public void remover(Long id) {
        pacienteDAO.remover(id);
    }

    public Paciente buscarPorId(Long id) {
        return pacienteDAO.buscarPorId(id);
    }

    public List<Paciente> listarTodos() {
        return pacienteDAO.listarTodos();
    }
}
