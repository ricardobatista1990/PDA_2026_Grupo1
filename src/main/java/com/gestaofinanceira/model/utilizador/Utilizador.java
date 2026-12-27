package com.gestaofinanceira.model.utilizador;

import com.gestaofinanceira.model.ValidacaoId;

import com.gestaofinanceira.model.EntidadeIdentificavel;

import java.time.LocalDateTime;

public class Utilizador implements EntidadeIdentificavel {
    public static final int MAX_NOME = 100;
    public static final int MAX_EMAIL = 255;
    public static final int TAMANHO_NIF = 9;
    public static final int MAX_PALAVRA_PASSE = 255;
    
    private static final String REGEX_EMAIL = "^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$";
    private static final String REGEX_NIF = "^[0-9]{9}$";

    private Long id;
    private TipoUtilizador tipoUtilizador;
    private String nome;
    private String email;
    private String nif; //opcional
    private String palavraPasse; //guarda sempre em hash, nunca texto simples
    private LocalDateTime dataRegisto;
    private LocalDateTime ultimoLogin;
    private int tentativasFalhadas;
    private boolean bloqueado;
    private LocalDateTime dataBloqueio;
    private boolean ativo = true;

    public Utilizador(){
        this.dataRegisto = LocalDateTime.now();
        this.tentativasFalhadas = 0;
        this.bloqueado = false;
    }

    //Construtor para novo utilizador sem NIF
    public Utilizador(TipoUtilizador tipoUtilizador, String nome, String email, String palavraPasse){
        this(tipoUtilizador, nome, email, null, palavraPasse);
    }

    //Construtor para novo utilizador com NIF opcional
    public Utilizador(TipoUtilizador tipoUtilizador, String nome, String email, String nif, String palavraPasse){
        this(null, tipoUtilizador, nome, email, nif, palavraPasse, LocalDateTime.now(), null, 0, false, null, true);
    }

    //Construtor completo
    public Utilizador(Long id, TipoUtilizador tipoUtilizador, String nome, String email, String nif, String palavraPasse, LocalDateTime dataRegisto, LocalDateTime ultimoLogin, 
                    int tentativasFalhadas, boolean bloqueado, LocalDateTime dataBloqueio, boolean ativo){
        ValidacaoId.validar(id);
                        if (id != null){
                            setId(id);
                        }
                        setTipoUtilizador(tipoUtilizador);
                        setNome(nome);
                        setEmail(email);
                        setNif(nif);
                        setPalavraPasse(palavraPasse);
                        setDataRegisto(dataRegisto);
                        setUltimoLogin(ultimoLogin);
                        setTentativasFalhadas(tentativasFalhadas);
                        setBloqueado(bloqueado);
                        setDataBloqueio(dataBloqueio);
                        setAtivo(ativo);
    }

    public Long getId(){
        return id;
    }

    public void setId(Long id){
        ValidacaoId.validar(id);
        if (this.id != null && !this.id.equals(id)) {
            throw new IllegalStateException("O identificador já foi atribuído e não pode ser alterado.");
        }
        this.id = id;
    }

    public TipoUtilizador getTipoUtilizador(){
        return tipoUtilizador;
    }

    public Long getTipoUtilizadorId(){
        return tipoUtilizador != null ? tipoUtilizador.getId() : null;
    }

    public void setTipoUtilizador(TipoUtilizador tipoUtilizador){
        if (tipoUtilizador == null){
            throw new IllegalArgumentException("O tipo de utilizador é obrigatório.");
        }
        this.tipoUtilizador = tipoUtilizador;
    }

    public String getNome(){
        return nome;
    }

    public void setNome(String nome){
        if (nome == null || nome.trim().isEmpty()){
            throw new IllegalArgumentException("O nome do utilizador é obrigatório.");
        }
        String valorLimpo = nome.trim();
        if (valorLimpo.length() > MAX_NOME){
            throw new IllegalArgumentException("O nome não pode exceder " + MAX_NOME + " caracteres.");
        }
        this.nome = valorLimpo;
    }

    public String getEmail(){
        return email;
    }

    public void setEmail(String email){
        if (email == null || email.trim().isEmpty()){
            throw new IllegalArgumentException("O e-mail do utilizador é obrigatório.");
        }
        String valorLimpo = email.trim().toLowerCase(java.util.Locale.ROOT);
        if (valorLimpo.length() > MAX_EMAIL){
            throw new IllegalArgumentException("O e-mail não pode exceder " + MAX_EMAIL + " caracteres.");
        }
        if (!valorLimpo.matches(REGEX_EMAIL)){
            throw new IllegalArgumentException("O formato do e-mail é inválido.");
        }
        this.email = valorLimpo;
    }

    public String getNif(){
        return nif;
    }

    public void setNif(String nif){
        String valorLimpo = (nif == null) ? "" : nif.trim();
        if (valorLimpo.isEmpty()){
            this.nif = null;
            return;
        }
        if (!valorLimpo.matches(REGEX_NIF)){
            throw new IllegalArgumentException("O NIF, quando indicado, deve conter exatamente " + TAMANHO_NIF + " dígitos numéricos.");
        }
        this.nif = valorLimpo;
    }

    public String getPalavraPasse(){
        return palavraPasse;
    }

    public void setPalavraPasse(String palavraPasse){
        if (palavraPasse == null || palavraPasse.trim().isEmpty()){
            throw new IllegalArgumentException("A palavra-passe (hash) é obrigatória.");
        }
        if (palavraPasse.length() > MAX_PALAVRA_PASSE){
            throw new IllegalArgumentException("A palavra-passe (hash) não pode exceder " + MAX_PALAVRA_PASSE + " caracteres.");
        }
        this.palavraPasse = palavraPasse;
    }

    public LocalDateTime getDataRegisto(){
        return dataRegisto;
    }

    public void setDataRegisto(LocalDateTime dataRegisto){
        if (dataRegisto == null){
            throw new IllegalArgumentException("A data de registo é obrigatória.");
        }
        this.dataRegisto = dataRegisto;
    }

    public LocalDateTime getUltimoLogin(){
        return ultimoLogin;
    }

    public void setUltimoLogin(LocalDateTime ultimoLogin){
        this.ultimoLogin = ultimoLogin;
    }

    public void registarUltimoLogin(LocalDateTime dataHora){
        if (dataHora == null){
            throw new IllegalArgumentException("A data/hora do último login não pode ser nula.");
        }
        this.ultimoLogin = dataHora;
    }

    public int getTentativasFalhadas(){
        return tentativasFalhadas;
    }

    public void setTentativasFalhadas(int tentativasFalhadas){
        if (tentativasFalhadas < 0){
            throw new IllegalArgumentException("O número de tentativas falhadas não pode ser negativo.");
        }
        this.tentativasFalhadas = tentativasFalhadas;
    }

    public void registarTentativaFalhada(){
        this.tentativasFalhadas++;
    }

    public void reiniciarTentativasFalhadas(){
        this.tentativasFalhadas = 0;
    }

    /** Uma conta só pode manter uma sessão se a conta e o seu tipo estiverem ativos. */
    public boolean podeManterSessao() {
        TipoUtilizador tipo = getTipoUtilizador();
        return isAtivo() && !isBloqueado() && tipo != null && tipo.isAtivo();
    }

    public boolean isBloqueado(){
        return bloqueado;
    }

    public void setBloqueado(boolean bloqueado){
        this.bloqueado = bloqueado;
        if (!bloqueado){
            this.dataBloqueio = null;
        }
    }

    public LocalDateTime getDataBloqueio(){
        return dataBloqueio;
    }

    public void setDataBloqueio(LocalDateTime dataBloqueio){
        if (!this.bloqueado && dataBloqueio != null){
            throw new IllegalArgumentException("Não pode existir data de bloqueio quando o utilizador não está bloqueado.");
        }
        this.dataBloqueio = dataBloqueio;
    }

    public void bloquear(LocalDateTime dataBloqueio){
        if (dataBloqueio == null){
            throw new IllegalArgumentException("A data de bloqueio é obrigatória ao bloquear a conta.");
        }
        this.bloqueado = true;
        this.dataBloqueio = dataBloqueio;
    }

    public void bloquear(){
        bloquear(LocalDateTime.now());
    }

    public void desbloquear(){
        this.bloqueado = false;
        this.dataBloqueio = null;
        this.tentativasFalhadas = 0;
    }

    public boolean isAtivo(){
        return ativo;
    }

    public void setAtivo(boolean ativo){
        if (!this.ativo && ativo) {
            throw new IllegalStateException("A desativação da conta é definitiva.");
        }
        this.ativo = ativo;
    }

    public void desativar(){
        this.ativo = false;
    }

    @Override
    public boolean equals(Object objeto) {
        if (this == objeto) {
            return true;
        }
        if (!(objeto instanceof Utilizador outro)) {
            return false;
        }
        return getId() != null && getId().equals(outro.getId());
    }

    @Override
    public int hashCode() {
        return Utilizador.class.hashCode();
    }

    @Override 
    public String toString(){
        //Nao inclui palavraPasse por seguranca
        return "Utilizador{"
                + "id=" + id
                + ", tipoUtilizador=" + (tipoUtilizador != null ? tipoUtilizador.getDesignacao() : "null")
                + ", nome='" + nome + '\''
                + ", email='" + email + '\''
                + ", nif='" + nif + '\''
                + ", dataRegisto=" + dataRegisto
                + ", ultimoLogin=" + ultimoLogin
                + ", tentativasFalhadas=" + tentativasFalhadas
                + ", bloqueado=" + bloqueado
                + ", dataBloqueio=" + dataBloqueio
                + ", ativo=" + ativo
                + '}';
    }
}
