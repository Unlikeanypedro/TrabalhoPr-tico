# =============================================================================
# Configura variáveis de ambiente para conexão com Supabase (sessão atual)
# Rode este script no PowerShell ANTES de iniciar o sistema:
#   .\configurar-supabase.ps1
#
# O .gitignore já ignora *.ps1? Não — este script não contém senha, é seguro
# versionar. A senha está vazia; preencha abaixo ou defina via $env antes.
# =============================================================================

# String JDBC (Session pooler do Supabase, funciona em redes IPv4 e IPv6)
$env:HOSPITAL_JDBC_URL = "jdbc:postgresql://aws-0-us-west-2.pooler.supabase.com:5432/postgres?sslmode=require"

# Usuário do banco no pooler: postgres.<project-ref>
$env:HOSPITAL_DB_USUARIO = "postgres.dxykzxwaromtmayxeiqe"

# SENHA DO BANCO — nunca deixe a senha em arquivo versionado.
# Defina apenas na sessão, antes de rodar este script:
#   $env:HOSPITAL_DB_SENHA = "sua-senha-real"
# (Se você usa o .env, o Spring Boot já o carrega sozinho e este script é opcional.)

# Limite do pool de conexões (opcional)
$env:HOSPITAL_DB_POOL = "5"

if ([string]::IsNullOrEmpty($env:HOSPITAL_DB_SENHA)) {
    Write-Warning "⚠️  HOSPITAL_DB_SENHA não definida. Defina antes de rodar o sistema:"
    Write-Warning "   $env:HOSPITAL_DB_SENHA = \"sua-senha-real\""
} else {
    Write-Host "✅ Variáveis de ambiente configuradas para Supabase." -ForegroundColor Green
    Write-Host "   URL:     $env:HOSPITAL_JDBC_URL"
    Write-Host "   Usuário: $env:HOSPITAL_DB_USUARIO"
    Write-Host "   Pool:    $env:HOSPITAL_DB_POOL"
}

# Depois de rodar este script, inicie o sistema:
#   .\mvnw.cmd spring-boot:run
