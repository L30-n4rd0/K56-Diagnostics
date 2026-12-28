# K56 Diagnostics • versão 1.0.1

O APK é instalado diretamente no aparelho. Esta pasta contém o código para revisão ou recompilação e não é necessária para usar o aplicativo.

## Primeira sessão

1. Em Configurações, permita o ponto flutuante. Caso apareça a lista do Android, selecione K56 Diagnostics e volte.
2. Para leituras adicionais, inicie o Shizuku e autorize o aplicativo pelo botão em Configurações. A análise básica também funciona sem essa etapa. A autorização do Shizuku é poderosa. A restrição a consultas de diagnóstico é implementada pelo código do aplicativo.
3. Volte, toque em Iniciar diagnóstico e permita a notificação. Aguarde a primeira leitura. Use o botão de início do Android e abra seu jogo.
4. O ponto pode ser movido. Cinza indica preparação, verde indica gravação com dados adicionais, amarelo indica coleta parcial e vermelho indica falha. Mesmo com verde, sensores individuais podem faltar.
5. Volte pelo ponto, pela notificação ou pelos aplicativos recentes. Toque em Encerrar acompanhamento e escolha Responder perguntas ou Pular perguntas. Todos os campos são opcionais.
6. Procure o ZIP em Download/K56-Diagnostics ou em Meus relatórios. O nome utiliza a hora local de início e recebe um sufixo se necessário. O compartilhamento depende da sua escolha. Para receber uma análise, anexe o ZIP na conversa.

## Limites da primeira versão

O aplicativo não usa internet, não executa su diretamente e não muda parâmetros de desempenho. Ele grava temporários privados, preferências e o ZIP de cada sessão. Tenta recuperar leituras gravadas se o processo for interrompido. Não desinstale nem limpe os dados antes de concluir a exportação. O histórico é local e pode exibir nomes de arquivos removidos manualmente.

A coleta pode incluir os nomes dos aplicativos em primeiro plano, modelo do aparelho e as respostas. Não inclua dados pessoais nas respostas. A identificação do aplicativo ativo e suas leituras extras dependem do Shizuku e do firmware. Evite abrir aplicativos sensíveis durante a análise. O relatório não inclui o conteúdo da tela, logcat completo nem uma lista dos aplicativos instalados. Não são feitos testes de estresse.

A frequência é de 5 ou 10 segundos após cada leitura. Os números de apresentação de quadros dependem de SurfaceFlinger e não medem diretamente os FPS internos do emulador. O aparelho pode bloquear ou limitar consultas de GPU, memória por processo e sensores. O modo de economia do Android pode interromper o serviço. O indicador e o monitoramento podem ter custo próprio. O aplicativo não diagnostica automaticamente a causa de problemas.

## Compilação opcional

Linux x86_64, Java 21 com keytool, Bash, zip, unzip, curl, openssl e sha256sum. Com os termos do Android SDK aceitos, rode bash prepare.sh, bash tests/test.sh e bash build.sh nessa ordem. O primeiro script baixa e verifica as dependências. O último cria o APK em .build. Use uma pasta exclusiva e guarde com segurança a chave local e o arquivo de senha. A chave privada usada no instalador de teste não é distribuída. Outra assinatura não permite instalar por cima dele.

Os testes locais exercitam a compactação, a recuperação do conteúdo e a detecção de arquivos incompletos. A assinatura, o alinhamento e o manifesto foram verificados. A instalação e a execução no K56 ainda não foram testadas.

## Atualização 1.0.1

Uma atualização exige o mesmo certificado da instalação anterior. Se houver uma sessão com leituras pendentes, volte a concluir e use Pular perguntas para manter respostas já registradas. Se o salvamento automático falhar, toque em Escolher onde salvar. O seletor do aparelho pode salvar no armazenamento interno ou no cartão. Cancelar preserva os registros privados. Um arquivo criado manualmente e interrompido pode ficar incompleto. Confira a confirmação no aplicativo.

O ZIP é escrito diretamente no destino e relido por inteiro, com validação do conteúdo e comparação CRC32 antes de limpar os dados da sessão. O tamanho informado pelo catálogo do Android não participa da validação. O código mantém acesso de leitura para compartilhar o relatório escolhido quando o provedor permite. Não solicita acesso geral a arquivos.

## Análise local no computador

Na pasta do projeto, com Python 3.9 ou superior, execute o comando abaixo. Substitua o caminho e o pacote pelos do teste. Sem a opção --app, o resumo inclui apenas o sistema.

```sh
python3 tools/resumo.py relatorio.zip --app com.exemplo.emulador
```

A ferramenta lê o ZIP diretamente e imprime um resumo em JSON. O intervalo cobre a primeira e a última amostra. A temperatura máxima é da bateria. Cada alerta corresponde a uma amostra com lowMemory ativo. O valor mínimo de RAM disponível inclui o efeito dos demais aplicativos. O PSS estima a memória do processo principal, dividindo proporcionalmente as páginas compartilhadas. Só entram na conta as leituras do pacote informado em primeiro plano. O valor null indica falta de dados. Cada arquivo lido tem limite de 64 MiB descompactado.

## Primeiro teste no K56

1. Use a instalação atual do Diagnostics 1.0.1. Registre a versão do emulador e mantenha as configurações de fábrica para estabelecer uma referência.
2. Escolha uma cena reproduzível, fixe o brilho e o intervalo de coleta e mantenha a mesma condição de carregamento. Aguarde um minuto de aquecimento antes da medição.
3. Colete cinco minutos na mesma cena. Encerre, exporte e confira o ZIP. Repita três vezes. Anote travamentos e se o jogo estava em velocidade normal.
4. Para comparar outra versão, repita nas mesmas condições. Compare a mediana e o pico de PSS com a quantidade de amostras válidas. Se não houver PSS, registre a lacuna. A RAM livre do sistema não permite atribuir uma economia ao emulador.

Para testar a ferramenta com dados simulados, rode `python3 -B -m unittest discover -s tests`. O código original é distribuído sob a [licença MIT](LICENSE). Mantenedor principal — Leonardo Neves Dutra ([@L30-n4rd0](https://github.com/L30-n4rd0)).
