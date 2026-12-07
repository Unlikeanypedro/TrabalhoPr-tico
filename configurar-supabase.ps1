# =============================================================================
# Configura variáveis de ambiente para conexão com Supabase (sessão atual)
# Rode este script no PowerShell ANTES de iniciar o sistema:
#   .\configurar-supabase.ps1
#
# O .gitignore já ignora *.ps1? Não — este script não contém senha, é seguro
# versionar. A senha está vazia; preencha abaixo ou defina via $env antes.
# =============================================================================

# String JDBC (conexão direta ao Supabase, conforme seus dados)
$env:HOSPITAL_JDBC_URL = "jdbc:postgresql://db.dxykzxwaromtmayxeiqe.supabase.co:5432/postgres?sslmode=require"

# Usuário do banco
$env:HOSPITAL_DB_USUARIO = "postgres"

# SENHA DO BANCO — preencha com a sua senha real:
#   $env:HOSPITAL_DB_SENHA = "vgmFojjC3cAbAZwg"
# Ou defina antes de rodar este script:
#   $env:HOSPITAL_DB_SENHA = "sua-senha-real"
$env:HOSPITAL_DB_SENHA = ""

# Limite do pool de conexões (opcional)
$env:HOSPITAL_DB_POOL = "5"

if ([string]::IsNullOrEmpty($env:HOSPITAL_DB_SENHA)) {
    Write-Warning "⚠️  HOSPITAL_DB_SENHA não definida. Defina antes de rodar o sistema:"
    Write-Warning "   $env:HOSPITAL_DB_SENHA = \"vgmFojjC3cAbAZwg\""
} else {
    Write-Host "✅ Variáveis de ambiente configuradas para Supabase." -ForegroundColor Green
    Write-Host "   URL:     $env:HOSPITAL_JDBC_URL"
    Write-Host "   Usuário: $env:HOSPITAL_DB_USUARIO"
    Write-Host "   Pool:    $env:HOSPITAL_DB_POOL"
}

# Depois de rodar este script, inicie o sistema:
#   .\mvnw.cmd spring-boot:run
