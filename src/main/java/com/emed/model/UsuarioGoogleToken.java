package com.emed.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "usuario_google_token")
public class UsuarioGoogleToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_token")
    private Long idToken;

    @OneToOne
    @JoinColumn(name = "id_usuario", unique = true)
    private Usuario usuario;

    @Column(name = "access_token", length = 2000)
    private String accessToken;

    @Column(name = "refresh_token", length = 2000)
    private String refreshToken;

    @Column(name = "expiry_epoch_seconds")
    private Long expiryEpochSeconds;

    @Column(name = "scopes", length = 1000)
    private String scopes;

    public UsuarioGoogleToken() {}

	public Long getIdToken() {
		return idToken;
	}

	public void setIdToken(Long idToken) {
		this.idToken = idToken;
	}

	public Usuario getUsuario() {
		return usuario;
	}

	public void setUsuario(Usuario usuario) {
		this.usuario = usuario;
	}

	public String getAccessToken() {
		return accessToken;
	}

	public void setAccessToken(String accessToken) {
		this.accessToken = accessToken;
	}

	public String getRefreshToken() {
		return refreshToken;
	}

	public void setRefreshToken(String refreshToken) {
		this.refreshToken = refreshToken;
	}

	public Long getExpiryEpochSeconds() {
		return expiryEpochSeconds;
	}

	public void setExpiryEpochSeconds(Long expiryEpochSeconds) {
		this.expiryEpochSeconds = expiryEpochSeconds;
	}

	public String getScopes() {
		return scopes;
	}

	public void setScopes(String scopes) {
		this.scopes = scopes;
	}

	public boolean isExpired() {
		if (expiryEpochSeconds == null)
			return true;
		return Instant.now().getEpochSecond() >= expiryEpochSeconds;
	}
}
