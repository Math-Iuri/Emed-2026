package com.emed.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "agendamento")
public class Agendamento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_agendamento")
    private Long idAgendamento;

    @Column(name = "data_hora")
    private LocalDateTime dataHora;

    @Column(name = "duracao_minutos")
    private Integer duracaoMinutos;

    @Column(name = "id_google_event", length = 200)
    private String idGoogleEvent;

    @ManyToOne
    @JoinColumn(name = "id_medico")
    private com.emed.model.Medico medico;

    @ManyToOne
    @JoinColumn(name = "id_paciente")
    private com.emed.model.Paciente paciente;

    @ManyToOne
    @JoinColumn(name = "id_servico")
    private com.emed.model.Servico servico;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 50)
    private AgendamentoStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "status_sincronizacao", length = 50)
    private SyncStatus statusSincronizacao;

    @ManyToOne
    @JoinColumn(name = "id_usuario", nullable = false)
    private com.emed.model.Usuario usuario;

    @Column(name = "observacoes", length = 2000)
    private String observacoes;

    @Column(name = "sincronizar_com_google")
    private Boolean sincronizarComGoogle = Boolean.TRUE;

    public Agendamento() {}

	public Long getIdAgendamento() {
		return idAgendamento;
	}

	public void setIdAgendamento(Long idAgendamento) {
		this.idAgendamento = idAgendamento;
	}

	public LocalDateTime getDataHora() {
		return dataHora;
	}

	public void setDataHora(LocalDateTime dataHora) {
		this.dataHora = dataHora;
	}

	public Integer getDuracaoMinutos() {
		return duracaoMinutos;
	}

	public void setDuracaoMinutos(Integer duracaoMinutos) {
		this.duracaoMinutos = duracaoMinutos;
	}

	public String getIdGoogleEvent() {
		return idGoogleEvent;
	}

	public void setIdGoogleEvent(String idGoogleEvent) {
		this.idGoogleEvent = idGoogleEvent;
	}

	public com.emed.model.Medico getMedico() {
		return medico;
	}

	public void setMedico(com.emed.model.Medico medico) {
		this.medico = medico;
	}

	public com.emed.model.Paciente getPaciente() {
		return paciente;
	}

	public void setPaciente(com.emed.model.Paciente paciente) {
		this.paciente = paciente;
	}

	public com.emed.model.Servico getServico() {
		return servico;
	}

	public void setServico(com.emed.model.Servico servico) {
		this.servico = servico;
	}

	public AgendamentoStatus getStatus() {
		return status;
	}

	public void setStatus(AgendamentoStatus status) {
		this.status = status;
	}

	public SyncStatus getStatusSincronizacao() {
		return statusSincronizacao;
	}

	public void setStatusSincronizacao(SyncStatus statusSincronizacao) {
		this.statusSincronizacao = statusSincronizacao;
	}

	public com.emed.model.Usuario getUsuario() {
		return usuario;
	}

	public void setUsuario(com.emed.model.Usuario usuario) {
		this.usuario = usuario;
	}

	public String getObservacoes() {
		return observacoes;
	}

	public void setObservacoes(String observacoes) {
		this.observacoes = observacoes;
	}

	public Boolean getSincronizarComGoogle() {
		return sincronizarComGoogle;
	}

	public void setSincronizarComGoogle(Boolean sincronizarComGoogle) {
		this.sincronizarComGoogle = sincronizarComGoogle;
	}
}
