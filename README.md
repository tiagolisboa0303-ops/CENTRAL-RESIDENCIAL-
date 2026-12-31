# Central Residencial Premium — 0.3.0
Android 9+ (API 28). AUXSOL, Spotify, brilho e uso dividido com Hik-Connect preservados da 0.2.1. A versão 0.3.0 possui identificador Android separado para instalar lado a lado com as outras versões de teste, pois a assinatura debug pode mudar a cada build; será necessário entrar no AUXSOL e autorizar mídia nesta instalação. A Central Fusion não é modificada.

## Interface Premium
- Fundo arquitetônico original desfocado, comprimido localmente no APK; sem download ou câmera de terceiros.
- Grafite, bronze e creme. Relógio e temperatura destacados; indicador solar circular relativo à potência nominal do inversor de 3 kW e sem valor quando a leitura é inválida.
- Em meia tela, módulos empilhados na ordem energia, segurança, Spotify; em tela larga, três módulos lado a lado. A adaptação usa a área disponível sem recriar a WebView ou a sessão Tuya, e permite rolagem em alturas menores.
- A aplicação Hik-Connect continua independente; o painel não captura nem altera sua interface ou câmeras.
- Dados, conectividade, controles e validações continuam reais conforme a API; sem valores de demonstração no aplicativo.
- Teste de métricas adaptativas sem dispositivo; layout e funcionalidade devem ser verificados no tablet antes de aposentar as versões anteriores.

## Smart Life / Tuya Cloud (uso pessoal)
Sem Home Assistant e sem servidor intermediário. O proprietário precisa ter projeto Tuya Cloud autorizado, dispositivo associado ao projeto e serviço IoT Core vigente. Use um projeto dedicado somente aos dispositivos necessários, com as menores permissões disponíveis. A aplicação não pede ou incorpora credenciais de terceiros. Não publique, envie por chat ou compartilhe Access Secret; digite-o somente no tablet pessoal protegido. Esta abordagem evita inserir chaves no APK e cifra as credenciais locais com Android Keystore, sem backup. Uma chave de projeto permanece sensível no cliente e não é adequada para distribuição pública; para produção, prefira autenticação via serviço intermediário com segredo mantido no servidor.
1. No painel Tuya, abra Cloud > projeto > Overview e localize Access ID (Client ID) e Access Secret. Localize o Device ID do alarme nas informações do dispositivo.
2. Na central, Ajustes > Smart Life: configurar / validar. Selecione a região correta (América Ocidental ou Oriental), digite os três campos e toque Validar leitura. Nenhuma escrita é feita nesse passo.
3. A central confirma que o dispositivo corresponde ao ID, está on-line segundo a Tuya e retorna seis estados booleanos distintos. Confira nome e estados com o Smart Life. Só confirme e autorize se o mapeamento foi validado previamente no dispositivo físico.
4. Com o mapeamento aprovado, ON/OFF envia unicamente switch_1 a switch_5; SOS/PARAR envia exclusivamente switch_6. Cada ação exige confirmação; para desarmar, confirme a credencial de bloqueio do tablet. Antes de enviar, há leitura completa e verificação de conexão. Depois, há consulta do estado. Nenhuma repetição automática de comando.
5. A consulta automática ocorre a cada 5 min com a central aberta; toque no estado ou use Ajustes > Smart Life: atualizar estado agora para consultar imediatamente. Uma consulta completa usa duas chamadas API; uso contínuo a cada 5 min representa cerca de 17.280 chamadas em 30 dias, além de autenticação e comandos. Confira a cota e validade do serviço antes de uso contínuo. O aplicativo não contrata planos.
6. Se algum estado não for conhecido ou o dispositivo estiver reportado off-line, os comandos ficam bloqueados. Estado parcial é mostrado explicitamente. A API informa o estado na nuvem: não comprova fisicamente a atuação. Mantenha o Smart Life oficial como contingência e realize testes presenciais controlados antes de depender da central.
7. Remova a autorização local em Ajustes quando desejar e revogue ou renove as chaves no painel Tuya se necessário.

API oficial (documentação): assinatura https://developer.tuya.com/en/docs/iot/new-singnature?id=Kbw0q34cs2e5g ; região https://developer.tuya.com/en/docs/iot/api-request?id=Ka4a8uuo1j4t4 ; serviços https://developer.tuya.com/en/docs/cloud/device-connection-service?id=Kb0b8geg6o761 .

## Build
Branch v0.3.0: JDK 17, SDK 34, Gradle 8.7. Teste de protocolo sem credenciais nem chamadas reais; assinatura APK de debug, API mínima, versão, SHA-256 e análise estática. Nenhum comando real foi executado durante CI. Teste de campo pendente.
