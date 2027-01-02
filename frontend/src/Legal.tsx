import { Link } from 'react-router'
import s from './app.module.css'

const updated = '1º de janeiro de 2027'

export function Privacy() {
  return (
    <main className={s.legal}>
      <Link to="/">Voltar ao IRON.LOG</Link>
      <h1>Política de Privacidade</h1>
      <p>Última atualização: {updated}. O IRON.LOG é um projeto pessoal de Gustavo Leão Mota, gratuito e em estudo de Java e Spring Boot. Esta política descreve o tratamento de dados conforme o comportamento real do sistema, sem promessa de auditoria externa.</p>
      <h2>Dados tratados</h2>
      <p>Cadastro: nome, e-mail, senha guardada apenas como hash Argon2id e fuso horário. Uso: disponibilidade semanal, missões, treinos (modalidade, duração, distância, exercícios, técnicas e anotações que você escrever), avaliações físicas autodeclaradas, desafios, XP, conquistas, mensagens exibidas e foto de perfil opcional, recodificada sem metadados. Registros técnicos de segurança guardam eventos de login, cadastro, redefinição e exclusão com o e-mail mascarado. Não coletamos localização, contatos, documentos nem dados de pagamento.</p>
      <p>Dados de treino e avaliação física podem revelar informações de saúde. Trate-os como sensíveis: registre só o que quiser guardar e nunca insira dados reais na conta pública de demonstração, cujos dados são fictícios e visíveis para qualquer visitante.</p>
      <h2>Finalidades e bases legais</h2>
      <p>Os dados servem para criar e proteger sua conta, planejar missões, registrar treinos, calcular progresso e recordes e enviar o link de redefinição de senha. A base principal é a execução do serviço que você pede ao criar a conta; registros de segurança se apoiam no legítimo interesse de prevenir abuso; foto e anotações são opcionais e dependem da sua escolha de enviá-las. Não vendemos dados, não exibimos publicidade e não usamos seus dados para treinar inteligência artificial. Não há IA no produto.</p>
      <h2>Cookies</h2>
      <p>Usamos apenas cookies essenciais: o de sessão (HttpOnly, inacessível ao JavaScript) e o de proteção CSRF. Não há cookies de publicidade nem de análise de audiência.</p>
      <h2>Compartilhamento e operadores</h2>
      <p>A aplicação roda em provedor de hospedagem (Render na demonstração pública), o banco PostgreSQL fica em provedor de banco de dados (Neon), as fontes são carregadas do Google Fonts e, se configurado, um provedor de e-mail envia a redefinição de senha. Esses operadores tratam os dados só para prestar o serviço. Não compartilhamos dados com anunciantes.</p>
      <h2>Retenção e exclusão</h2>
      <p>Seus dados ficam enquanto a conta existir. Você pode excluir a foto a qualquer momento e excluir a conta inteira no perfil, confirmando a senha: a exclusão apaga conta, sessões e todos os registros vinculados. Cópias de segurança do provedor de banco, quando existirem no plano contratado, expiram conforme o plano e não são usadas para outra finalidade.</p>
      <h2>Seus direitos</h2>
      <p>Você pode acessar e exportar seus dados em JSON no perfil, corrigir nome, fuso e foto, excluir registros e a conta, e pedir informações sobre o tratamento pelo perfil do responsável no GitHub (github.com/G-Leao). Também pode peticionar à Autoridade Nacional de Proteção de Dados (ANPD).</p>
      <h2>Segurança</h2>
      <p>Senhas com Argon2id, sessão em cookie HttpOnly, proteção CSRF, limite de tentativas, consultas sempre filtradas pela sua conta, cabeçalhos de segurança e erros sem detalhe interno. Nenhum sistema é invulnerável: use senha única e avise pelo canal acima se notar algo estranho.</p>
    </main>
  )
}

export function Terms() {
  return (
    <main className={s.legal}>
      <Link to="/">Voltar ao IRON.LOG</Link>
      <h1>Termos de Uso</h1>
      <p>Última atualização: {updated}. O IRON.LOG é um projeto pessoal e gratuito de Gustavo Leão Mota, feito também como estudo de Java e Spring Boot. Ao criar uma conta, você concorda com estes termos e com a <Link to="/privacidade">Política de Privacidade</Link>.</p>
      <h2>O serviço</h2>
      <p>O IRON.LOG ajuda a planejar treinos, registrar o que foi feito e acompanhar progresso por XP, níveis e recordes calculados dos seus próprios registros. Os registros são autodeclarados: o sistema não comprova que um treino aconteceu e não substitui orientação médica, de educação física ou de qualquer profissional de saúde. Treine dentro dos seus limites e procure profissionais para prescrição e avaliação.</p>
      <h2>Conta e demonstração</h2>
      <p>Você é responsável pela sua senha e pelo que registra. A conta de demonstração é pública, tem dados fictícios, pode ser recriada a qualquer momento e não deve receber dados reais. Não tente acessar dados de outra conta, sobrecarregar o serviço ou burlar limites de uso.</p>
      <h2>Preço, cobrança e cancelamento</h2>
      <p>O uso é gratuito. Não há plano pago, cobrança, assinatura, cupom ou pagamento dentro do produto; portanto, não há cancelamento de assinatura nem reembolso a processar. Se um dia houver cobrança, estes termos serão atualizados antes, com preço e condições claros. Você pode encerrar sua conta a qualquer momento no perfil, com exclusão dos dados conforme a Política de Privacidade.</p>
      <h2>Disponibilidade e mudanças</h2>
      <p>Por ser projeto pessoal em hospedagem gratuita, o serviço pode ficar lento, dormir sem uso, mudar ou sair do ar sem aviso prévio. Funcionalidades podem ser ajustadas; mudanças relevantes nestes termos serão publicadas nesta página com nova data.</p>
      <h2>Licença</h2>
      <p>O código é aberto sob a licença MIT indicada no repositório. Seus registros continuam seus: você pode exportá-los e excluí-los quando quiser.</p>
    </main>
  )
}
