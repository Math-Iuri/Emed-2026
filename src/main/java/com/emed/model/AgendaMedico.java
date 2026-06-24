package com.emed.model;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalTime;

@Entity
@Table(name = "agenda_medico")
public class AgendaMedico {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_agenda")
    private Long idAgenda;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_medico")
    private Medico medico;

    /**
     * Dia da semana: 1 = Segunda, 2 = Terça, ... 7 = Domingo.
     * Se dataExcecao estiver preenchida, este registro aplica-se apenas a essa data 
     */
    @Column(name = "dia_semana")
    private Integer diaSemana;

    @Column(name = "inicio")
    private LocalTime inicio;

    @Column(name = "fim")
    private LocalTime fim;

    // intervalo
    @Column(name = "intervalo_inicio")
    private LocalTime intervaloInicio;

    @Column(name = "intervalo_fim")
    private LocalTime intervaloFim;

    @Column(name = "data_excecao")
    private LocalDate dataExcecao;

    @Column(name = "ativo")
    private boolean ativo = true;

    public AgendaMedico() {}

	public Long getIdAgenda() {
		return idAgenda;
	}

	public void setIdAgenda(Long idAgenda) {
		this.idAgenda = idAgenda;
	}

	public Medico getMedico() {
		return medico;
	}

	public void setMedico(Medico medico) {
		this.medico = medico;
	}

	public Integer getDiaSemana() {
		return diaSemana;
	}

	public void setDiaSemana(Integer diaSemana) {
		this.diaSemana = diaSemana;
	}

	public LocalTime getInicio() {
		return inicio;
	}

	public void setInicio(LocalTime inicio) {
		this.inicio = inicio;
	}

	public LocalTime getFim() {
		return fim;
	}

	public void setFim(LocalTime fim) {
		this.fim = fim;
	}

	public LocalTime getIntervaloInicio() {
		return intervaloInicio;
	}

	public void setIntervaloInicio(LocalTime intervaloInicio) {
		this.intervaloInicio = intervaloInicio;
	}

	public LocalTime getIntervaloFim() {
		return intervaloFim;
	}

	public void setIntervaloFim(LocalTime intervaloFim) {
		this.intervaloFim = intervaloFim;
	}

	public LocalDate getDataExcecao() {
		return dataExcecao;
	}

	public void setDataExcecao(LocalDate dataExcecao) {
		this.dataExcecao = dataExcecao;
	}

	public boolean isAtivo() {
		return ativo;
	}

	public void setAtivo(boolean ativo) {
		this.ativo = ativo;
	}
}
