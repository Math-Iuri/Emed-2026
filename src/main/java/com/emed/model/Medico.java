package com.emed.model;

import jakarta.persistence.*;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "medico")
@PrimaryKeyJoinColumn(name = "id_pessoa")
public class Medico extends Pessoa {

    @Column(unique = true)
    private String crm;

    private String especialidade;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "medico_servico",
        joinColumns = @JoinColumn(name = "id_medico"),
        inverseJoinColumns = @JoinColumn(name = "id_servico"))
    private Set<Servico> servicos = new HashSet<>();

    public Medico() {}

	public String getCrm() {
		return crm;
	}

	public void setCrm(String crm) {
		this.crm = crm;
	}

	public String getEspecialidade() {
		return especialidade;
	}

	public void setEspecialidade(String especialidade) {
		this.especialidade = especialidade;
	}

	public Set<Servico> getServicos() {
		return servicos;
	}

	public void setServicos(Set<Servico> servicos) {
		this.servicos = servicos;
	}
    
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null) return false;
        if (getClass() != o.getClass()) return false;
        Medico other = (Medico) o;
        Long id = this.getIdPessoa();
        Long otherId = other.getIdPessoa();
        return id != null && id.equals(otherId);
    }

    @Override
    public int hashCode() {
        Long id = this.getIdPessoa();
        return id != null ? id.hashCode() : 0;
    }

}
