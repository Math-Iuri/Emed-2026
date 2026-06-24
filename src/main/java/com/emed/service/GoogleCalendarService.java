package com.emed.service;

import com.emed.config.DBConfig;
import com.emed.dao.UsuarioGoogleTokenDAO;
import com.emed.model.Agendamento;
import com.emed.model.Usuario;
import com.emed.model.UsuarioGoogleToken;
import com.google.api.client.auth.oauth2.Credential;
import com.google.api.client.googleapis.auth.oauth2.*;
import com.google.api.client.googleapis.javanet.GoogleNetHttpTransport;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.JsonFactory;
import com.google.api.client.json.jackson2.JacksonFactory;
import com.google.api.client.googleapis.auth.oauth2.GoogleTokenResponse;
import com.google.api.client.util.DateTime;
import com.google.api.client.util.store.MemoryDataStoreFactory;
import com.google.api.client.extensions.java6.auth.oauth2.AuthorizationCodeInstalledApp;
import com.google.api.client.extensions.jetty.auth.oauth2.LocalServerReceiver;
import com.google.api.services.calendar.Calendar;
import com.google.api.services.calendar.model.*;
import jakarta.persistence.EntityManagerFactory;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.time.Instant;
import java.util.Collections;
import java.util.List;

public class GoogleCalendarService {

    private static final String CREDENTIALS_RESOURCE = "/credentials/credentials.json";
    private static final JsonFactory JSON_FACTORY = JacksonFactory.getDefaultInstance();
    private static final List<String> SCOPES = Collections.singletonList("https://www.googleapis.com/auth/calendar");

    private final UsuarioGoogleTokenDAO tokenDAO;
    private final NetHttpTransport httpTransport;

    public GoogleCalendarService() throws Exception {
        EntityManagerFactory emf = DBConfig.criarEntityManagerFactory();
        this.tokenDAO = new UsuarioGoogleTokenDAO(emf);
        this.httpTransport = GoogleNetHttpTransport.newTrustedTransport();
    }

    public Credential authorizeAndStoreForUsuario(Usuario usuario) throws Exception {
        InputStream in = GoogleCalendarService.class.getResourceAsStream(CREDENTIALS_RESOURCE);
        if (in == null) throw new IllegalStateException("Arquivo de credenciais não encontrado em " + CREDENTIALS_RESOURCE);

        GoogleClientSecrets clientSecrets = GoogleClientSecrets.load(JSON_FACTORY, new InputStreamReader(in));

        GoogleAuthorizationCodeFlow flow = new GoogleAuthorizationCodeFlow.Builder(
                httpTransport, JSON_FACTORY, clientSecrets, SCOPES)
                .setAccessType("offline")
                .setApprovalPrompt("force")
                .setDataStoreFactory(new MemoryDataStoreFactory())
                .build();

        LocalServerReceiver receiver = new LocalServerReceiver.Builder().setPort(0).build();
        Credential credential = new AuthorizationCodeInstalledApp(flow, receiver).authorize(String.valueOf(usuario.getIdUsuario()));

        UsuarioGoogleToken t = tokenDAO.buscarPorUsuarioId(usuario.getIdUsuario());
        if (t == null) t = new UsuarioGoogleToken();
        t.setUsuario(usuario);
        t.setAccessToken(credential.getAccessToken());
        t.setRefreshToken(credential.getRefreshToken());
        Long expiry = credential.getExpirationTimeMilliseconds() != null ? credential.getExpirationTimeMilliseconds() / 1000L : null;
        t.setExpiryEpochSeconds(expiry);
        t.setScopes(String.join(",", SCOPES));
        tokenDAO.salvar(t);

        return credential;
    }

    public String criarEventoParaUsuario(Agendamento a, Usuario usuario) throws Exception {
        if (usuario == null) throw new IllegalArgumentException("Usuário é obrigatório para criar evento.");

        Credential cred = credentialForUsuario(usuario);
        if (cred == null) {
            cred = authorizeAndStoreForUsuario(usuario);
        }

        Calendar service = new Calendar.Builder(httpTransport, JSON_FACTORY, cred)
                .setApplicationName("Emed")
                .build();

        Event event = new Event();
        String titulo = (a.getServico() != null && a.getServico().getNome() != null) ? a.getServico().getNome() : "Agendamento";
        event.setSummary(titulo);
        String descricao = "Paciente: " + (a.getPaciente() != null ? a.getPaciente().getNome() : "-");
        if (a.getPaciente() != null && a.getPaciente().getResponsavel() != null) {
            descricao += "\nResponsável: " + a.getPaciente().getResponsavel().getNome();
        }
        if (a.getObservacoes() != null) descricao += "\nObservações: " + a.getObservacoes();
        event.setDescription(descricao);

        EventDateTime start = new EventDateTime();
        start.setDateTime(new DateTime(java.util.Date.from(a.getDataHora().atZone(java.time.ZoneId.systemDefault()).toInstant())));
        event.setStart(start);

        EventDateTime end = new EventDateTime();
        end.setDateTime(new DateTime(java.util.Date.from(a.getDataHora().plusMinutes(a.getDuracaoMinutos()).atZone(java.time.ZoneId.systemDefault()).toInstant())));
        event.setEnd(end);

        java.util.List<EventAttendee> attendees = new java.util.ArrayList<>();
        if (a.getMedico() != null && a.getMedico().getEmail() != null && !a.getMedico().getEmail().isBlank()) {
            attendees.add(new EventAttendee().setEmail(a.getMedico().getEmail()));
        }

        // Paciente menor de idade / com responsável vinculado: o convite vai SOMENTE
        // para o e-mail do responsável, não para o e-mail da criança.
        if (a.getPaciente() != null) {
            com.emed.model.Pessoa responsavel = a.getPaciente().getResponsavel();
            if (responsavel != null && responsavel.getEmail() != null && !responsavel.getEmail().isBlank()) {
                attendees.add(new EventAttendee().setEmail(responsavel.getEmail()));
            } else if (a.getPaciente().getEmail() != null && !a.getPaciente().getEmail().isBlank()) {
                attendees.add(new EventAttendee().setEmail(a.getPaciente().getEmail()));
            }
        }

        if (!attendees.isEmpty()) event.setAttendees(attendees);

        Event created = service.events().insert("primary", event).execute();

        UsuarioGoogleToken t = tokenDAO.buscarPorUsuarioId(usuario.getIdUsuario());
        if (t != null) {
            t.setAccessToken(cred.getAccessToken());
            Long expiry = cred.getExpirationTimeMilliseconds() != null ? cred.getExpirationTimeMilliseconds() / 1000L : null;
            t.setExpiryEpochSeconds(expiry);
            tokenDAO.salvar(t);
        }

        return created.getId();
    }

    public boolean removerEventoParaUsuario(String googleEventId, Usuario usuario) throws Exception {
        if (usuario == null) throw new IllegalArgumentException("Usuário é obrigatório para remover evento.");
        if (googleEventId == null) return false;

        Credential cred = credentialForUsuario(usuario);
        if (cred == null) {
            return false;
        }

        Calendar service = new Calendar.Builder(httpTransport, JSON_FACTORY, cred)
                .setApplicationName("Emed")
                .build();

        service.events().delete("primary", googleEventId).execute();

        UsuarioGoogleToken t = tokenDAO.buscarPorUsuarioId(usuario.getIdUsuario());
        if (t != null) {
            t.setAccessToken(cred.getAccessToken());
            Long expiry = cred.getExpirationTimeMilliseconds() != null ? cred.getExpirationTimeMilliseconds() / 1000L : null;
            t.setExpiryEpochSeconds(expiry);
            tokenDAO.salvar(t);
        }

        return true;
    }

    private Credential credentialForUsuario(Usuario usuario) throws Exception {
        UsuarioGoogleToken t = tokenDAO.buscarPorUsuarioId(usuario.getIdUsuario());
        if (t == null) return null;

        InputStream in = GoogleCalendarService.class.getResourceAsStream(CREDENTIALS_RESOURCE);
        if (in == null) throw new IllegalStateException("Arquivo de credenciais não encontrado em " + CREDENTIALS_RESOURCE);
        GoogleClientSecrets clientSecrets = GoogleClientSecrets.load(JSON_FACTORY, new InputStreamReader(in));

        GoogleAuthorizationCodeFlow flow = new GoogleAuthorizationCodeFlow.Builder(
                httpTransport, JSON_FACTORY, clientSecrets, SCOPES)
                .setAccessType("offline")
                .setApprovalPrompt("force")
                .setDataStoreFactory(new MemoryDataStoreFactory())
                .build();

        GoogleTokenResponse tokenResponse = new GoogleTokenResponse()
                .setAccessToken(t.getAccessToken())
                .setRefreshToken(t.getRefreshToken())
                .setExpiresInSeconds(t.getExpiryEpochSeconds() != null ? Math.max(0L, t.getExpiryEpochSeconds() - Instant.now().getEpochSecond()) : null);

        Credential cred = flow.createAndStoreCredential(tokenResponse, String.valueOf(usuario.getIdUsuario()));

        try {
            if (cred.getExpiresInSeconds() != null && cred.getExpiresInSeconds() <= 60 && cred.getRefreshToken() != null) {
                boolean ok = cred.refreshToken();
                if (ok) {
                    UsuarioGoogleToken updated = tokenDAO.buscarPorUsuarioId(usuario.getIdUsuario());
                    if (updated == null) updated = new UsuarioGoogleToken();
                    updated.setUsuario(usuario);
                    updated.setAccessToken(cred.getAccessToken());
                    updated.setRefreshToken(cred.getRefreshToken());
                    Long expiry = cred.getExpirationTimeMilliseconds() != null ? cred.getExpirationTimeMilliseconds() / 1000L : null;
                    updated.setExpiryEpochSeconds(expiry);
                    updated.setScopes(String.join(",", SCOPES));
                    tokenDAO.salvar(updated);
                }
            }
        } catch (Exception ex) {
            return null;
        }

        return cred;
    }
}