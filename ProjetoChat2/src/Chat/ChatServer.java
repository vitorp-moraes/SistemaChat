package Chat;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Scanner;
import java.util.concurrent.ConcurrentHashMap;

public class ChatServer {

    private static final Gson gson = new Gson();

    // Banco de Dados em Memória
    private static final Map<String, String> tokensAtivos = new ConcurrentHashMap<>();
    private static final Map<String, UsuarioRecord> usuariosDb = new ConcurrentHashMap<>();

    // Inicializa o Admin estático assim que o servidor rodar
    static {
        usuariosDb.put("admin", new UsuarioRecord("admin", "123456", "adm"));
    }

    private static class UsuarioRecord {
        String nome; String senha; String token;
        UsuarioRecord(String nome, String senha, String token) {
            this.nome = nome; this.senha = senha; this.token = token;
        }
    }

    // ==========================================================
    // CLASSE DE SESSÃO DA CONEXÃO TCP (O SEGREDO DA SEGURANÇA)
    // ==========================================================
    private static class SessaoTCP {
        String tokenLogado = ""; // Guarda quem está usando ESTE Socket
    }

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);
        int porta = 12345;

        System.out.println("=================================");
        System.out.println("   INICIALIZAÇÃO DO SERVIDOR     ");
        System.out.println("=================================");
        System.out.print("Digite a porta para iniciar o Servidor (Pressione Enter para 12345): ");
        
        String portaStr = scanner.nextLine().trim();
        if (!portaStr.isEmpty()) {
            try { porta = Integer.parseInt(portaStr); } 
            catch (NumberFormatException e) { System.out.println("[AVISO] Utilizando a porta padrão 12345."); }
        }

        System.out.println("\nServidor Iterativo iniciado na porta " + porta + "...");

        try (ServerSocket serverSocket = new ServerSocket(porta)) {
            while (true) {
                try (Socket clientSocket = serverSocket.accept()) {
                    System.out.println("\nCliente conectado: " + clientSocket.getInetAddress());
                    atenderCliente(clientSocket);
                } catch (Exception e) {
                    System.err.println("Erro ao processar conexão: " + e.getMessage());
                }
            }
        } catch (Exception e) { e.printStackTrace(); }
    }

    private static void atenderCliente(Socket socket) throws Exception {
        // MÁGICA AQUI: Instancia uma Sessão para controlar a segurança desta conexão!
        SessaoTCP sessao = new SessaoTCP();

        try (
            BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), "UTF-8"));
            PrintWriter out = new PrintWriter(socket.getOutputStream(), true)
        ) {
            String linhaRecebida;
            while ((linhaRecebida = in.readLine()) != null) {
                System.out.println("Recebido: " + linhaRecebida);
                try {
                    JsonObject request = gson.fromJson(linhaRecebida, JsonObject.class);
                    if (!request.has("op")) {
                        enviarErro(out, "Operação não informada.");
                        continue;
                    }
                    
                    // Repassa o json e a SESSÃO para o roteador de segurança
                    if (!rotearOperacao(request.get("op").getAsString(), request, out, sessao)) {
                        System.out.println("Encerrando conexão com cliente (Logout efetuado).");
                        break;
                    }
                } catch (JsonSyntaxException e) { enviarErro(out, "JSON mal formatado."); }
            }
        }
    }

    private static boolean rotearOperacao(String op, JsonObject request, PrintWriter out, SessaoTCP sessao) {
        switch (op) {
            case "login": processarLogin(request, out, sessao); return true;
            case "logout": processarLogout(request, out, sessao); return true;
            case "cadastrarUsuario": processarCadastro(request, out); return true; // Cadastro não exige sessão
            
            case "consultarUsuario": processarConsulta(request, out, sessao); return true;
            case "atualizarUsuario": processarAtualizacao(request, out, sessao); return true;
            case "deletarUsuario": processarDelecao(request, out, sessao); return true;
            
            // Novas Operações ADM
            case "consultarUsuariosAdmin": processarConsultarUsuariosAdmin(request, out, sessao); return true;
            case "consultarUsuarioAdmin": processarConsultarUsuarioAdmin(request, out, sessao); return true;
            case "atualizarUsuarioAdmin": processarAtualizarUsuarioAdmin(request, out, sessao); return true;
            case "deletarUsuarioAdmin": processarDeletarUsuarioAdmin(request, out, sessao); return true;
            
            default: enviarErro(out, "Operação desconhecida."); return true;
        }
    }

    // ==========================================
    // MÉTODOS DE OPERAÇÃO COMUM
    // ==========================================
    
    private static void processarCadastro(JsonObject request, PrintWriter out) {
        String nome = request.has("nome") ? request.get("nome").getAsString() : "";
        String usuario = request.has("usuario") ? request.get("usuario").getAsString() : "";
        String senha = request.has("senha") ? request.get("senha").getAsString() : "";

        if (nome.trim().isEmpty() || usuario.trim().isEmpty() || senha.trim().isEmpty()) {
            enviarErro(out, "Todos os campos devem estar preenchidos."); return;
        }
        if (!usuario.matches("^[a-zA-Z0-9]{5,20}$")) { enviarErro(out, "Usuário inválido."); return; }
        if (!senha.matches("^[0-9]{6}$")) { enviarErro(out, "Senha inválida. Exatamente 6 dígitos numéricos."); return; }
        if (usuariosDb.containsKey(usuario)) { enviarErro(out, "Usuário já cadastrado."); return; }

        String token = gerarToken(usuario);
        usuariosDb.put(usuario, new UsuarioRecord(nome, senha, token));
        enviarResposta(out, new MensagemResponse("200", "Cadastrado com sucesso"));
    }

    private static void processarLogin(JsonObject request, PrintWriter out, SessaoTCP sessao) {
        String usuario = request.has("usuario") ? request.get("usuario").getAsString() : "";
        String senha = request.has("senha") ? request.get("senha").getAsString() : "";
        UsuarioRecord user = usuariosDb.get(usuario);

        if (user != null && user.senha.equals(senha)) {
            tokensAtivos.put(user.token, usuario);
            
            // MARCA A SESSÃO NESTA CONEXÃO TCP!
            sessao.tokenLogado = user.token;
            
            enviarResposta(out, new LoginResponse("200", user.token));
        } else { enviarErro(out, "Usuário ou senha inválidos"); }
    }

    private static void processarLogout(JsonObject request, PrintWriter out, SessaoTCP sessao) {
        String token = request.has("token") ? request.get("token").getAsString() : "";
        if (tokensAtivos.containsKey(token) && !token.trim().isEmpty()) {
            tokensAtivos.remove(token);
            
            // Limpa a sessão ao sair
            sessao.tokenLogado = "";
            
            enviarResposta(out, new MensagemResponse("200", "logout efetuado"));
        } else { enviarErro(out, "Erro ao efetuar logout"); }
    }

    private static void processarConsulta(JsonObject request, PrintWriter out, SessaoTCP sessao) {
        String token = request.has("token") ? request.get("token").getAsString() : "";
        String usuarioAlvo = request.has("usuario") ? request.get("usuario").getAsString() : "";

        // Proteção contra forja de token entre usuários comuns!
        if (!token.equals(sessao.tokenLogado)) {
            enviarErro(out, "Acesso Negado: O token enviado não bate com a sessão desta conexão."); return;
        }

        if (token.trim().isEmpty() || usuarioAlvo.trim().isEmpty()) {
            enviarErro(out, "Token e Usuário são obrigatórios."); return;
        }

        String donoDoToken = tokensAtivos.get(token);
        if (donoDoToken == null || !donoDoToken.equals(usuarioAlvo)) {
            enviarErro(out, "Acesso negado: O token fornecido não pertence a este usuário."); return;
        }

        UsuarioRecord user = usuariosDb.get(donoDoToken);
        if (user != null) enviarResposta(out, new ConsultaResponse("200", user.nome, usuarioAlvo));
    }

    private static void processarAtualizacao(JsonObject request, PrintWriter out, SessaoTCP sessao) {
        String token = request.has("token") ? request.get("token").getAsString() : "";
        String usuarioAlvo = request.has("usuario") ? request.get("usuario").getAsString() : "";
        String nome = request.has("nome") ? request.get("nome").getAsString() : "";
        String senha = request.has("senha") ? request.get("senha").getAsString() : "";

        // Proteção contra forja
        if (!token.equals(sessao.tokenLogado)) {
            enviarErro(out, "Acesso Negado: Você está tentando usar o token de outra pessoa."); return;
        }

        if (token.trim().isEmpty() || usuarioAlvo.trim().isEmpty()) {
            enviarErro(out, "Token e Usuário são obrigatórios."); return;
        }

        String donoDoToken = tokensAtivos.get(token);
        if (donoDoToken == null || !donoDoToken.equals(usuarioAlvo)) {
            enviarErro(out, "Acesso negado: O token fornecido não pertence a este usuário."); return;
        }

        if (nome.trim().isEmpty() && senha.trim().isEmpty()) {
            enviarErro(out, "Preencha pelo menos um campo (Nome ou Senha) para atualizar."); return;
        }

        UsuarioRecord user = usuariosDb.get(donoDoToken);
        if (user != null) {
            if (!nome.trim().isEmpty()) user.nome = nome;
            if (!senha.trim().isEmpty()) {
                if (senha.matches("^[0-9]{6}$")) user.senha = senha;
                else { enviarErro(out, "Senha inválida. Exatamente 6 dígitos numéricos."); return; }
            }
            enviarResposta(out, new MensagemResponse("200", "Atualizado com sucesso"));
        } else { enviarErro(out, "Erro ao localizar usuário."); }
    }

    private static void processarDelecao(JsonObject request, PrintWriter out, SessaoTCP sessao) {
        String token = request.has("token") ? request.get("token").getAsString() : "";
        String usuarioAlvo = request.has("usuario") ? request.get("usuario").getAsString() : "";

        // Proteção contra forja
        if (!token.equals(sessao.tokenLogado)) {
            enviarErro(out, "Acesso Negado: O token enviado não bate com a sessão logada."); return;
        }

        if (token.trim().isEmpty() || usuarioAlvo.trim().isEmpty()) {
             enviarErro(out, "Token e Usuário são obrigatórios."); return;
        }

        String donoDoToken = tokensAtivos.get(token);
        if (donoDoToken == null || !donoDoToken.equals(usuarioAlvo)) {
            enviarErro(out, "Acesso negado: O token fornecido não pertence a este usuário."); return;
        }

        if (donoDoToken.equals("admin")) { enviarErro(out, "O administrador principal não pode ser apagado."); return; }
        
        if (usuariosDb.remove(donoDoToken) != null) {
            tokensAtivos.remove(token);
            enviarResposta(out, new MensagemResponse("200", "Deletado com sucesso"));
        } else { enviarErro(out, "Erro ao deletar."); }
    }

    // ==========================================
    // MÉTODOS DE OPERAÇÃO ADMINISTRADOR BLINDADOS
    // ==========================================

    private static void processarConsultarUsuariosAdmin(JsonObject request, PrintWriter out, SessaoTCP sessao) {
        // PROTEÇÃO SUPREMA: Confere se o túnel atual realmente fez login como admin!
        if (!"adm".equals(sessao.tokenLogado)) {
            enviarErro(out, "Acesso Bloqueado: Usuário comum tentando forjar operação de Administrador."); return;
        }

        String tokenAdm = request.has("token_admin") ? request.get("token_admin").getAsString() : "";
        if (!"adm".equals(tokenAdm)) { enviarErro(out, "Deve ser ADM para consultar a lista"); return; }

        List<UsuarioSimples> lista = new ArrayList<>();
        for (Map.Entry<String, UsuarioRecord> entry : usuariosDb.entrySet()) {
            lista.add(new UsuarioSimples(entry.getKey(), entry.getValue().nome));
        }
        enviarResposta(out, new ListaUsuariosResponse("200", lista));
    }

    private static void processarConsultarUsuarioAdmin(JsonObject request, PrintWriter out, SessaoTCP sessao) {
        if (!"adm".equals(sessao.tokenLogado)) {
            enviarErro(out, "Acesso Bloqueado: Usuário comum tentando forjar operação de Administrador."); return;
        }

        String tokenAdm = request.has("token_admin") ? request.get("token_admin").getAsString() : "";
        if (!"adm".equals(tokenAdm)) { enviarErro(out, "Token Inválido"); return; }

        String usuarioAlvo = request.has("usuario") ? request.get("usuario").getAsString() : "";
        UsuarioRecord user = usuariosDb.get(usuarioAlvo);
        
        if (user != null) {
            enviarResposta(out, new ConsultaResponse("200", user.nome, usuarioAlvo));
        } else { enviarErro(out, "Usuário não encontrado."); }
    }

    private static void processarAtualizarUsuarioAdmin(JsonObject request, PrintWriter out, SessaoTCP sessao) {
        if (!"adm".equals(sessao.tokenLogado)) {
            enviarErro(out, "Acesso Bloqueado: Usuário comum tentando forjar operação de Administrador."); return;
        }

        String tokenAdm = request.has("token_admin") ? request.get("token_admin").getAsString() : "";
        if (!"adm".equals(tokenAdm)) { enviarErro(out, "Token Inválido"); return; }

        String usuarioAlvo = request.has("usuario") ? request.get("usuario").getAsString() : "";
        UsuarioRecord user = usuariosDb.get(usuarioAlvo);
        
        if (user == null) { enviarErro(out, "Usuário não encontrado."); return; }

        String novoNome = request.has("nome") ? request.get("nome").getAsString() : "";
        String novaSenha = request.has("senha") ? request.get("senha").getAsString() : "";

        if (!novoNome.isEmpty()) user.nome = novoNome;
        if (!novaSenha.isEmpty()) {
            if (novaSenha.matches("^[0-9]{6}$")) user.senha = novaSenha;
            else { enviarErro(out, "A senha deve conter exatamente 6 números."); return; }
        }
        enviarResposta(out, new MensagemResponse("200", "Usuario atualizado com sucesso"));
    }

    private static void processarDeletarUsuarioAdmin(JsonObject request, PrintWriter out, SessaoTCP sessao) {
        if (!"adm".equals(sessao.tokenLogado)) {
            enviarErro(out, "Acesso Bloqueado: Usuário comum tentando forjar operação de Administrador."); return;
        }

        String tokenAdm = request.has("token_admin") ? request.get("token_admin").getAsString() : "";
        if (!"adm".equals(tokenAdm)) { enviarErro(out, "Token Inválido"); return; }

        String usuarioAlvo = request.has("usuario") ? request.get("usuario").getAsString() : "";
        if (usuarioAlvo.equals("admin")) { enviarErro(out, "O administrador estático não pode ser apagado."); return; }

        UsuarioRecord user = usuariosDb.remove(usuarioAlvo);
        if (user != null) {
            tokensAtivos.remove(user.token); 
            enviarResposta(out, new MensagemResponse("200", "Usuario deletado com sucesso"));
        } else { enviarErro(out, "Usuário não encontrado para deleção."); }
    }

    // ==========================================
    // FUNÇÕES AUXILIARES E DTOs DE SAÍDA
    // ==========================================

    private static String gerarToken(String usuario) { return "usr_" + usuario; }

    private static void enviarResposta(PrintWriter out, Object respostaModelo) {
        String json = gson.toJson(respostaModelo);
        System.out.println("Enviado: " + json);
        out.println(json);
    }

    private static void enviarErro(PrintWriter out, String mensagem) {
        enviarResposta(out, new MensagemResponse("401", mensagem));
    }

    private static class LoginResponse {
        String resposta; String token;
        LoginResponse(String resposta, String token) { this.resposta = resposta; this.token = token; }
    }

    private static class MensagemResponse {
        String resposta; String mensagem;
        MensagemResponse(String resposta, String mensagem) { this.resposta = resposta; this.mensagem = mensagem; }
    }

    private static class ConsultaResponse {
        String resposta; String nome; String usuario;
        ConsultaResponse(String resposta, String nome, String usuario) {
            this.resposta = resposta; this.nome = nome; this.usuario = usuario;
        }
    }

    private static class UsuarioSimples {
        String usuario; String nome;
        UsuarioSimples(String u, String n) { this.usuario = u; this.nome = n; }
    }

    private static class ListaUsuariosResponse {
        String resposta;
        List<UsuarioSimples> lista_usuarios;
        ListaUsuariosResponse(String resposta, List<UsuarioSimples> lista_usuarios) {
            this.resposta = resposta; this.lista_usuarios = lista_usuarios;
        }
    }
}