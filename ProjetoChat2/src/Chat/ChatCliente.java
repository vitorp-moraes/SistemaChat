package Chat;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.Scanner;

public class ChatCliente {

    private Socket socket;
    private BufferedReader in;
    private PrintWriter out;
    private final Gson gson = new Gson();
    private final Scanner scanner = new Scanner(System.in);
    
    // Variáveis para permitir Reconexão Automática
    private String serverIp;
    private int serverPort;

    // Sessão do Usuário
    private String tokenAtual = "";

    public static void main(String[] args) {
        ChatCliente app = new ChatCliente();
        app.iniciar();
    }

    public void iniciar() {
        System.out.println("=================================");
        System.out.println("  CONFIGURAÇÃO DE REDE DO CHAT   ");
        System.out.println("=================================");
        
        System.out.print("Digite o IP do servidor (Pressione Enter para localhost): ");
        this.serverIp = scanner.nextLine().trim();
        if (serverIp.isEmpty()) {
            serverIp = "127.0.0.1"; 
        }

        System.out.print("Digite a Porta do servidor (Pressione Enter para 12345): ");
        String portaStr = scanner.nextLine().trim();
        this.serverPort = 12345; 
        if (!portaStr.isEmpty()) {
            try {
                serverPort = Integer.parseInt(portaStr);
            } catch (NumberFormatException e) {
                System.out.println("[AVISO] Porta inválida. Usando a padrão 12345.");
            }
        }

        // Tenta a primeira conexão
        conectar(serverIp, serverPort);

        boolean rodando = true;
        while (rodando) {
            exibirMenu();
            System.out.print("Escolha uma opção: ");
            String opcao = scanner.nextLine().trim();

            try {
                switch (opcao) {
                    case "1": 
                    	cadastrarUsuario(); 
                    break;
                    
                    case "2": 
                    	login(); 
                    break;
                    
                    case "3": 
                    	consultarUsuario(); 
                    break;
                    
                    case "4": 
                    	atualizarUsuario(); 
                    break;
                    
                    case "5": 
                    	deletarUsuario(); 
                    break;
                    
                    case "6": 
                    	logout(); 
                    break;
                    
                    case "7": 
                        rodando = false; 
                        System.out.println("Saindo do sistema...");
                        break;
                        
                    case "8": 
                        if ("adm".equals(tokenAtual)) consultarTodosUsuariosAdmin(); 
                        else System.out.println("Opção inválida."); 
                    break;
                    
                    case "9": 
                        if ("adm".equals(tokenAtual)) consultarUsuarioAdmin(); 
                        else System.out.println("Opção inválida."); 
                    break;
                    
                    case "10": 
                        if ("adm".equals(tokenAtual)) atualizarUsuarioAdmin(); 
                        else System.out.println("Opção inválida."); 
                    break;
                    
                    case "11": 
                        if ("adm".equals(tokenAtual)) deletarUsuarioAdmin(); 
                        else System.out.println("Opção inválida."); 
                    break;
                    
                    default:
                        System.out.println("Opção inválida. Tente novamente.\n");
                }
            } catch (Exception e) {
                System.out.println("\n[AVISO DE REDE] A conexão com o servidor foi interrompida.");
                System.out.println("Detalhe: " + e.getMessage());
                
                this.tokenAtual = "";
                desconectar();
            }
        }
        desconectar();
    }

    private void exibirMenu() {
        System.out.println("\n=================================");
        System.out.println("          MENU DO CHAT           ");
        System.out.println(" Status: " + (tokenAtual.isEmpty() ? "Deslogado" : "Logado (Token ativo)"));
        System.out.println("=================================");
        System.out.println("1. Cadastrar");
        System.out.println("2. Login");
        System.out.println("3. Consultar usuário");
        System.out.println("4. Atualizar");
        System.out.println("5. Deletar");
        System.out.println("6. Logout");
        System.out.println("7. Sair");
        
        if ("adm".equals(tokenAtual)) {
            System.out.println("------- ÁREA RESTRITA (ADM) -----");
            System.out.println("8. Listar Todos os Usuários");
            System.out.println("9. Consultar Usuário Específico");
            System.out.println("10. Atualizar Outro Usuário");
            System.out.println("11. Deletar Outro Usuário");
        }
        
        System.out.println("=================================");
    }


    private boolean conectar(String ip, int porta) {
        try {
            System.out.println("\nTentando conectar a " + ip + ":" + porta + "...");
            this.socket = new Socket(ip, porta);
            this.in = new BufferedReader(new InputStreamReader(socket.getInputStream(), "UTF-8"));
            this.out = new PrintWriter(socket.getOutputStream(), true);
            System.out.println("[SUCESSO] Conectado ao servidor!");
            return true;
        } catch (Exception e) {
            System.out.println("[ERRO] Não foi possível conectar ao servidor.");
            return false;
        }
    }

    private void desconectar() {
        try {
            if (in != null) in.close();
            if (out != null) out.close();
            if (socket != null) socket.close();
        } catch (Exception e) {}
    }

    private boolean garantirConexao() {
        if (socket == null || socket.isClosed()) {
            return conectar(this.serverIp, this.serverPort);
        }
        return true;
    }

    private void enviarRequisicao(Object reqDTO) {
        String json = gson.toJson(reqDTO);
        System.out.println("\n[LOG TX] -> " + json);
        out.println(json);
    }

    private JsonObject lerResposta() throws Exception {
        String jsonResposta = in.readLine();
        if (jsonResposta == null) {
            throw new Exception("Conexão encerrada pelo servidor.");
        }
        System.out.println("[LOG RX] <- " + jsonResposta + "\n");
        
        try {
            return gson.fromJson(jsonResposta, JsonObject.class);
        } catch (JsonSyntaxException e) {
            throw new Exception("JSON inválido recebido: " + jsonResposta);
        }
    }

    private void cadastrarUsuario() throws Exception {
    	
    	if (!tokenAtual.isEmpty()) {
            System.out.println("[AVISO DE SEGURANÇA] Você já está logado no sistema.");
            System.out.println("Para cadastrar uma nova conta, faça o Logout (Opção 6) primeiro.");
            return;
        }
    	
        if (!garantirConexao()) return;

        System.out.print("Digite o Nome: ");
        String nome = scanner.nextLine();
        System.out.print("Digite o Usuário (5 a 20 caracteres): ");
        String usuario = scanner.nextLine();
        System.out.print("Digite a Senha (exatamente 6 dígitos numéricos): ");
        String senha = scanner.nextLine();

        ChatDTO.CadastroRequest req = new ChatDTO.CadastroRequest("cadastrarUsuario", nome, usuario, senha);
        enviarRequisicao(req);

        JsonObject resposta = lerResposta();
        exibirMensagemDoServidor(resposta);
    }

    private void login() throws Exception {
        if (!tokenAtual.isEmpty()) {
            System.out.println("[AVISO] Você já está logado. Faça logout primeiro.");
            return;
        }
        if (!garantirConexao()) return;

        System.out.print("Usuário: ");
        String usuario = scanner.nextLine();
        System.out.print("Senha: ");
        String senha = scanner.nextLine();

        ChatDTO.LoginRequest req = new ChatDTO.LoginRequest("login", usuario, senha);
        enviarRequisicao(req);

        JsonObject resposta = lerResposta();
        String codigo = resposta.has("resposta") ? resposta.get("resposta").getAsString() : "";

        if ("200".equals(codigo)) {
            this.tokenAtual = resposta.get("token").getAsString();
            System.out.println("[SUCESSO] Login efetuado! Sessão iniciada.");
        } else {
            exibirMensagemDoServidor(resposta);
        }
    }

    private void consultarUsuario() throws Exception {
        if (tokenAtual.isEmpty()) {
            System.out.println("[AVISO] Operação exige autenticação. Faça login.");
            return;
        }
        if (!garantirConexao()) return;
        
        System.out.print("Token do Usuário: "); String t = scanner.nextLine();
        System.out.print("Usuário (Login): "); String u = scanner.nextLine();

        enviarRequisicao(new ChatDTO.AcaoUsuarioRequest("consultarUsuario", t, u));

        JsonObject resposta = lerResposta();
        String codigo = resposta.has("resposta") ? resposta.get("resposta").getAsString() : "";

        if ("200".equals(codigo)) {
            System.out.println("\n--- DADOS DO USUÁRIO ---");
            System.out.println("Nome: " + resposta.get("nome").getAsString());
            System.out.println("Usuário: " + resposta.get("usuario").getAsString());
            System.out.println("------------------------");
        } else {
            exibirMensagemDoServidor(resposta);
        }
    }

    private void atualizarUsuario() throws Exception {
		if (tokenAtual.isEmpty() || !garantirConexao()) return;
		        
		System.out.print("Token do Usuário: "); 
		String t = scanner.nextLine();
		
        System.out.print("Usuário (Login): "); 
        String u = scanner.nextLine();
        
        System.out.print("Novo Nome: "); 
        String nome = scanner.nextLine();
        
        System.out.print("Nova Senha (6 dígitos): "); 
        String senha = scanner.nextLine();

        enviarRequisicao(new ChatDTO.AtualizarRequest("atualizarUsuario", t, u, nome, senha));

        JsonObject resposta = lerResposta();
        exibirMensagemDoServidor(resposta);
    }

    private void deletarUsuario() throws Exception {
        if (tokenAtual.isEmpty()) {
            System.out.println("[AVISO] Operação exige autenticação. Faça login.");
            return;
        }
        if (!garantirConexao()) return;
        
        System.out.print("Token do Usuário: "); 
        String t = scanner.nextLine();
        
        System.out.print("Usuário (Login): "); 
        String u = scanner.nextLine();

        System.out.print("Tem certeza que deseja deletar sua conta? (S/N): ");
        String confirmacao = scanner.nextLine();
        
        if (confirmacao.equalsIgnoreCase("S")) {
        	enviarRequisicao(new ChatDTO.AcaoUsuarioRequest("deletarUsuario", t, u));

            JsonObject resposta = lerResposta();
            exibirMensagemDoServidor(resposta);
            
            if ("200".equals(obterResposta(resposta)) && t.equals(tokenAtual)) { 
                this.tokenAtual = ""; 
                desconectar();
            }
        } else {
            System.out.println("Operação cancelada.");
        }
    }

    private void logout() throws Exception {
        if (tokenAtual.isEmpty()) {
            System.out.println("[AVISO] Você já está deslogado.");
            return;
        }
        if (!garantirConexao()) return;

        ChatDTO.TokenRequest req = new ChatDTO.TokenRequest("logout", tokenAtual);
        enviarRequisicao(req);
        
        System.out.println("[SUCESSO] Logout efetuado. O Servidor encerrou a conexão e a fila foi liberada.");
        
        this.tokenAtual = ""; 
        desconectar(); // Fechamos do nosso lado também para limpar a memória
    }
    
    private void consultarTodosUsuariosAdmin() throws Exception {
        if (!garantirConexao()) return;
        enviarRequisicao(new ChatDTO.AdminSimplesRequest("consultarUsuariosAdmin", tokenAtual));
        JsonObject resposta = lerResposta();

        if ("200".equals(obterResposta(resposta))) {
            System.out.println("\n--- LISTA DE USUÁRIOS NO BANCO ---");
            JsonArray lista = resposta.getAsJsonArray("lista_usuarios");
            
            int contador = 1; // Criamos o contador igual ao do servidor do amigo
            for (JsonElement element : lista) {
                JsonObject user = element.getAsJsonObject();
                
                // Puxa as chaves dinâmicas: "usuario1", "usuario2", "nome1", "nome2"...
                String chaveUser = "usuario" + contador;
                String chaveNome = "nome" + contador;
                
                // Previne crash caso o servidor dele mande algo fora do padrão
                if (user.has(chaveUser) && user.has(chaveNome)) {
                    String u = user.get(chaveUser).getAsString();
                    String n = user.get(chaveNome).getAsString();
                    System.out.println("Usuário: " + u + " | Nome: " + n);
                }
                contador++;
            }
        } else { 
            exibirMensagemDoServidor(resposta); 
        }
    }

    private void consultarUsuarioAdmin() throws Exception {
        if (!garantirConexao()) return;
        System.out.print("Digite o 'login/usuario' alvo: "); String alvo = scanner.nextLine();

        enviarRequisicao(new ChatDTO.AdminUsuarioRequest("consultarUsuarioAdmin", tokenAtual, alvo));
        JsonObject resposta = lerResposta();

        if ("200".equals(obterResposta(resposta))) {
            System.out.println("-> Encontrado! Nome: " + resposta.get("nome").getAsString() + " | Usuário: " + resposta.get("usuario").getAsString());
        } else { exibirMensagemDoServidor(resposta); }
    }

    private void atualizarUsuarioAdmin() throws Exception {
        if (!garantirConexao()) return;
        System.out.print("Digite o 'login/usuario' que deseja alterar: "); String alvo = scanner.nextLine();
        System.out.print("Novo Nome (deixe vazio para não alterar): "); String nome = scanner.nextLine();
        System.out.print("Nova Senha (deixe vazio para não alterar): "); String senha = scanner.nextLine();

        enviarRequisicao(new ChatDTO.AdminAtualizarRequest("atualizarUsuarioAdmin", tokenAtual, alvo, nome, senha));
        exibirMensagemDoServidor(lerResposta());
    }

    private void deletarUsuarioAdmin() throws Exception {
        if (!garantirConexao()) return;
        System.out.print("Digite o 'login/usuario' a ser BANIDO do sistema: "); String alvo = scanner.nextLine();

        System.out.print("Tem certeza absoluta? (S/N): ");
        if (scanner.nextLine().equalsIgnoreCase("S")) {
            enviarRequisicao(new ChatDTO.AdminUsuarioRequest("deletarUsuarioAdmin", tokenAtual, alvo));
            exibirMensagemDoServidor(lerResposta());
        }
    }
    
    private String obterResposta(JsonObject json) { return json.has("resposta") ? json.get("resposta").getAsString() : ""; }

    private void exibirMensagemDoServidor(JsonObject json) {
        String codigo = json.has("resposta") ? json.get("resposta").getAsString() : "Desconhecido";
        String msg = json.has("mensagem") ? json.get("mensagem").getAsString() : "Sem detalhes do servidor.";
        
        if ("200".equals(codigo)) {
            System.out.println("[SUCESSO] " + msg);
        } else if ("401".equals(codigo)) {
            System.out.println("[ERRO/401] " + msg);
        } else {
            System.out.println("[RETORNO " + codigo + "] " + msg);
        }
    }
}