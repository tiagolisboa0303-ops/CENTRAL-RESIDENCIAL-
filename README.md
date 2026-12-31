# Central Residencial — 0.2.0 (teste funcional)
Android 9+ (API 28), layout e cores da 0.1.0, com Hik-Connect em tela dividida. A versão 0.1.0 continua na branch main. A versão de teste 0.2 usa um identificador Android separado para instalar lado a lado sem apagar a anterior, pois a assinatura debug do CI pode mudar. Será preciso entrar no AUXSOL e autorizar mídia nesta nova instalação.

## Testes
- Abra o Hik-Connect e a central em tela dividida.
- AUXSOL: toque em Conectar, entre no portal oficial e selecione a usina. Cookies e armazenamento WebView são mantidos localmente; cookies são sincronizados ao sair do portal e ao suspender o aplicativo. Leitura a cada 15 segundos e recarga a cada 5 minutos somente quando há leitura válida, portal oculto e sem erro. A sessão depende do portal; seu login não é coletado.
- Spotify: mantenha o app oficial e autorize acesso de mídia se desejar controles. Não há novas permissões e ACCESS_NETWORK_STATE foi removida por não ser utilizada; a permissão de listener continua necessária para Spotify e pode causar alertas de proteção em APK de teste.
- A versão anterior pode ser usada normalmente; a 0.2 não modifica o Central Fusion.

## Smart Life / Tuya
A integração usa a API REST autorizada do Home Assistant, que oferece integração oficial Tuya. Requer uma instância Home Assistant configurada pelo proprietário e origem HTTPS com certificado válido. Não há servidor nem conta configurados no APK. A compatibilidade das entidades do alarme ainda precisa ser comprovada no equipamento real.
1. No Home Assistant, adicione Tuya em Configurações > Dispositivos e serviços e associe o Smart Life por código de usuário e QR conforme https://www.home-assistant.io/integrations/tuya/.
2. Confirme que os seis canais são entidades switch independentes. Compare os cinco setores e a sirene com o Smart Life, inclusive o comportamento do comando Ligar todos. Se algum canal não for identificável, não autorize.
3. Crie um token de acesso de usuário dedicado no Home Assistant (evite administrador). Não envie o token por chat ou GitHub.
4. Na central: Ajustes > Smart Life: configurar / validar. Digite no tablet a origem HTTPS, token e seis entidades switch distintas; a última deve ser a sirene.
5. A leitura inicial não envia comandos. Confira o mapeamento e confirme manualmente. A autorização fica cifrada com Android Keystore, sem backup. Pode removê-la em Ajustes e revogar o token no servidor.
6. ON/OFF envia somente aos cinco setores; SOS/PARAR envia somente à sirene. Cada comando exige confirmação; desarmar exige credencial de bloqueio do tablet. Estado parcial é explícito; sem conexão ou estado conhecido nenhum comando é enviado. O resultado é consultado novamente na integração, não comprova fisicamente a atuação do equipamento. O app não repete automaticamente comandos.
7. Antes de depender do painel, teste presencialmente os quatro comandos e verifique os canais e a sirene; mantenha Smart Life como controle oficial de contingência.

## Build
Workflow na branch v0.2.0: Java 17, SDK 34, Gradle 8.7, APK debug; valida assinatura, API mínima, versão e SHA-256. Não é uma assinatura de produção. Teste de campo pendente. A análise estática é adicional.
