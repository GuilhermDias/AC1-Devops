package org.example.ac1devops.progression.api;

/**
 * Cadastro de colaboradores (RF01). Colaborador e aluno sao o mesmo registro, com o mesmo id: esta
 * fachada acrescenta os dados de cadastro sem mudar a {@link StudentProgressionApi} (RPC4).
 */
public interface ColaboradoresApi {

    /**
     * @throws EmailAlreadyUsedException se o e-mail ja pertencer a outro colaborador
     */
    ColaboradorDTO create(CreateColaboradorRequestDTO request);

    /**
     * @throws ColaboradorNotFoundException se nao existir colaborador com o {@code id} informado
     */
    ColaboradorDTO get(Long id);

    /** Pagina ordenada por id. */
    ColaboradorPageDTO list(int page, int size);
}
