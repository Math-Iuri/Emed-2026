package com.emed.service;

import com.emed.config.DBConfig;
import com.emed.dao.AgendaMedicoDAO;
import com.emed.model.AgendaMedico;
import com.emed.model.Medico;
import jakarta.persistence.EntityManagerFactory;
import javafx.util.Pair;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

public class AgendaMedicoService {

    private final AgendaMedicoDAO agendaDAO;

    public AgendaMedicoService() {
        EntityManagerFactory emf = DBConfig.criarEntityManagerFactory();
        this.agendaDAO = new AgendaMedicoDAO(emf);
    }

    public AgendaMedico salvar(AgendaMedico a) {
        if (a.getMedico() == null) throw new IllegalArgumentException("Médico é obrigatório.");
        if (a.getInicio() == null || a.getFim() == null) throw new IllegalArgumentException("Horário de início e fim são obrigatórios.");
        if (a.getInicio().isAfter(a.getFim())) throw new IllegalArgumentException("Horário de início deve ser antes do fim.");
        // intervalo dentro do expediente
        if (a.getIntervaloInicio() != null && a.getIntervaloFim() != null) {
            if (a.getIntervaloInicio().isBefore(a.getInicio()) || a.getIntervaloFim().isAfter(a.getFim())
                    || a.getIntervaloInicio().isAfter(a.getIntervaloFim())) {
                throw new IllegalArgumentException("Intervalo inválido: verifique horários de intervalo.");
            }
        }
        return agendaDAO.salvar(a);
    }

    public void remover(Long id) {
        agendaDAO.remover(id);
    }

    public AgendaMedico buscarPorId(Long id) {
        return agendaDAO.buscarPorId(id);
    }

    public List<AgendaMedico> listarTodos() {
        return agendaDAO.listarTodos();
    }

    public List<AgendaMedico> listarPorMedicoEData(Long medicoId, LocalDate data) {
        return agendaDAO.listarPorMedicoEData(medicoId, data);
    }

    public List<AgendaMedico> criarAgendaPadraoParaMedico(Medico medico) {
        List<AgendaMedico> criadas = new ArrayList<>();
        for (int dia = 1; dia <= 5; dia++) {
            AgendaMedico a = new AgendaMedico();
            a.setMedico(medico);
            a.setDiaSemana(dia);
            a.setInicio(LocalTime.of(8, 0));
            a.setFim(LocalTime.of(18, 0));
            a.setIntervaloInicio(LocalTime.of(12, 0));
            a.setIntervaloFim(LocalTime.of(13, 0));
            a.setAtivo(true);
            criadas.add(agendaDAO.salvar(a));
        }
        return criadas;
    }

    public boolean estaDisponivel(Long medicoId, LocalDateTime inicio, LocalDateTime fim) {
        try {
            LocalDate dia = inicio.toLocalDate();
            List<AgendaMedico> agendas = listarPorMedicoEData(medicoId, dia);
            if (agendas == null || agendas.isEmpty()) {
                return true;
            }

            // Exceção sempre sobrescreve o registro padrão do dia da semana para essa data específica.
            List<AgendaMedico> aplicaveis = filtrarAplicaveis(agendas);

            for (AgendaMedico a : aplicaveis) {
                // se registro marcado como inativo (isAtivo() == false), considera indisponível
                if (!a.isAtivo()) {
                    LocalDateTime ai = LocalDateTime.of(dia, a.getInicio());
                    LocalDateTime af = LocalDateTime.of(dia, a.getFim());
                    if (ai.isBefore(fim) && af.isAfter(inicio)) return false;
                }

                // intervalo (almoço)
                if (a.getIntervaloInicio() != null && a.getIntervaloFim() != null) {
                    LocalDateTime ii = LocalDateTime.of(dia, a.getIntervaloInicio());
                    LocalDateTime ifim = LocalDateTime.of(dia, a.getIntervaloFim());
                    if (ii.isBefore(fim) && ifim.isAfter(inicio)) return false;
                }

                // fora do expediente
                if (a.getInicio() != null && a.getFim() != null) {
                    LocalDateTime expedienteInicio = LocalDateTime.of(dia, a.getInicio());
                    LocalDateTime expedienteFim = LocalDateTime.of(dia, a.getFim());
                    if (inicio.isBefore(expedienteInicio) || inicio.isAfter(expedienteFim.minusSeconds(1))) {
                        return false;
                    }
                }
            }
            return true;
        } catch (Exception ex) {
            ex.printStackTrace();
            return true;
        }
    }

    /**
     * Se houver pelo menos uma exceção (dataExcecao != null) na lista, retorna apenas
     * as exceções (elas substituem totalmente o registro padrão do dia da semana para
     * aquela data). Caso contrário, retorna os registros padrão normalmente.
     */
    private List<AgendaMedico> filtrarAplicaveis(List<AgendaMedico> agendas) {
        List<AgendaMedico> excecoes = new ArrayList<>();
        List<AgendaMedico> padrao = new ArrayList<>();
        for (AgendaMedico a : agendas) {
            if (a == null) continue;
            if (a.getDataExcecao() != null) excecoes.add(a);
            else padrao.add(a);
        }
        return !excecoes.isEmpty() ? excecoes : padrao;
    }

    /**
     * Lista intervalos de indisponibilidade do médico no dia 
     */
    public List<Pair<LocalDateTime, LocalDateTime>> listarIntervalosIndisponiveis(Long medicoId, LocalDate dia) {
        List<Pair<LocalDateTime, LocalDateTime>> saida = new ArrayList<>();
        try {
            List<AgendaMedico> agendas = listarPorMedicoEData(medicoId, dia);
            if (agendas == null) return saida;
            List<AgendaMedico> aplicaveis = filtrarAplicaveis(agendas);
            for (AgendaMedico a : aplicaveis) {
                if (!a.isAtivo() && a.getInicio() != null && a.getFim() != null) {
                    saida.add(new Pair<>(LocalDateTime.of(dia, a.getInicio()), LocalDateTime.of(dia, a.getFim())));
                }
                if (a.getIntervaloInicio() != null && a.getIntervaloFim() != null) {
                    saida.add(new Pair<>(LocalDateTime.of(dia, a.getIntervaloInicio()), LocalDateTime.of(dia, a.getIntervaloFim())));
                }
            }
        } catch (Exception ex) {
            ex.printStackTrace();
        }
        return saida;
    }
}