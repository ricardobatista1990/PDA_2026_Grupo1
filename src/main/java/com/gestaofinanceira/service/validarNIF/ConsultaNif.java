package com.gestaofinanceira.service.validarNIF;

/**
 * Peça que pergunta a uma API externa (nif.pt) os dados de uma empresa portuguesa.
 * <p>
 * A ligação real (REST/JSON, com a chave guardada em {@code ConfiguracaoApi}) fica para quando
 * houver acesso à API. Os testes usam uma peça falsa.
 */
public interface ConsultaNif {

    /**
     * @param nif NIF português com 9 dígitos (já validado)
     * @return os dados da empresa, ou {@code null} se a API não a conhecer
     * @throws Exception se a API falhar (sem internet, limite de pedidos, etc.)
     */
    DadosEmpresa consultar(String nif) throws Exception;

    /**
     * Resposta da API: denominação legal e CAE da empresa.
     */
    final class DadosEmpresa {

        private final String denominacao;
        private final String cae;

        public DadosEmpresa(String denominacao, String cae) {
            this.denominacao = denominacao;
            this.cae = cae;
        }

        public String getDenominacao() {
            return denominacao;
        }

        public String getCae() {
            return cae;
        }
    }
}
