package Chat;

public class ChatDTO {

    public static class CadastroRequest {
        String op;
        String nome;
        String usuario;
        String senha;

        public CadastroRequest(String op, String nome, String usuario, String senha) {
            this.op = op;
            this.nome = nome;
            this.usuario = usuario;
            this.senha = senha;
        }
    }

    public static class LoginRequest {
        String op;
        String usuario;
        String senha;

        public LoginRequest(String op, String usuario, String senha) {
            this.op = op;
            this.usuario = usuario;
            this.senha = senha;
        }
    }

    // --- MUDANÇA 1: Adicionado o campo 'usuario' ---
    public static class AtualizarRequest {
        String op;
        String token;
        String usuario; // NOVO CAMPO
        String nome;
        String senha;

        public AtualizarRequest(String op, String token, String usuario, String nome, String senha) {
            this.op = op;
            this.token = token;
            this.usuario = usuario; // NOVO CAMPO
            this.nome = nome;
            this.senha = senha;
        }
    }

    // --- MUDANÇA 2: Novo DTO para Consulta e Deleção (exige Token e Usuário) ---
    public static class AcaoUsuarioRequest {
        String op;
        String token;
        String usuario;

        public AcaoUsuarioRequest(String op, String token, String usuario) {
            this.op = op;
            this.token = token;
            this.usuario = usuario;
        }
    }

    // O TokenRequest original fica mantido APENAS para o Logout (que só precisa do token)
    public static class TokenRequest {
        String op;
        String token;

        public TokenRequest(String op, String token) {
            this.op = op;
            this.token = token;
        }
    }

    // ... (Os DTOs de Admin continuam exatamente iguais abaixo desta linha) ...
    public static class AdminSimplesRequest {
        String op; String token_admin;
        public AdminSimplesRequest(String op, String token_admin) {
            this.op = op; this.token_admin = token_admin;
        }
    }

    public static class AdminUsuarioRequest {
        String op; String token_admin; String usuario;
        public AdminUsuarioRequest(String op, String token_admin, String usuario) {
            this.op = op; this.token_admin = token_admin; this.usuario = usuario;
        }
    }

    public static class AdminAtualizarRequest {
        String op; String token_admin; String usuario; String nome; String senha;
        public AdminAtualizarRequest(String op, String token_admin, String usuario, String nome, String senha) {
            this.op = op; this.token_admin = token_admin; this.usuario = usuario;
            this.nome = nome; this.senha = senha;
        }
    }
}