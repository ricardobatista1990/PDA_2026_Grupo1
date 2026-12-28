package com.gestaofinanceira.service;

import java.awt.Color;

/** Paletas dos documentos. Correspondem a navigation, action e soft em margem.css. */
public enum AmbienteExportacao {
    PESSOAL("Pessoal", 0x005B55, 0x008566, 0xE5F3EE),
    AGREGADO("Agregado", 0x172E43, 0x087E87, 0xE6F1F2);

    private final String nome;
    private final Color navegacao;
    private final Color acao;
    private final Color fundo;

    AmbienteExportacao(String nome, int navegacao, int acao, int fundo) {
        this.nome = nome;
        this.navegacao = new Color(navegacao);
        this.acao = new Color(acao);
        this.fundo = new Color(fundo);
    }

    public String nome() { return nome; }
    public Color navegacao() { return navegacao; }
    public Color acao() { return acao; }
    public Color fundo() { return fundo; }
}
