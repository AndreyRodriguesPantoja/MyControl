<div align="center">

# 📺 MyControl
**ESSE PROJETO NASCEU DE UMA NECESSIDADE MINHA E DA RAIVA DOS AD'S EXCESSIVO NOS APLICATIVOS DE CONTROLE "FREE".**

Se de alguma forma foi útil para você esse aplicativo, me de um feedback, e como não testei em algumas tv's não sei se vai funcionar 100%

Não precisa cadastrar nada de GOOGLE ou CRIAR CONTA, é 100% FREE.

**Use o celular como controle remoto da sua TV.**
Volume, canais, setas, teclado e mais. Sem conta, sem anúncios, grátis e de código aberto.

<br>

[![INSTALAR APK](https://img.shields.io/badge/INSTALAR-APK-brightgreen?style=for-the-badge)](https://github.com/AndreyRodriguesPantoja/MyControl/releases/latest/download/mycontrol.apk)

<sub>Toque no botão verde **pelo celular** para baixar o aplicativo.<br>
O botão não apareceu? [Use este link direto](https://github.com/AndreyRodriguesPantoja/MyControl/releases/latest/download/mycontrol.apk).</sub>

<br>

![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
[![Última versão](https://img.shields.io/github/v/release/SEUUSUARIO/MyControl?label=vers%C3%A3o)](https://github.com/SEUUSUARIO/MyControl/releases/latest)
[![Licença: MIT](https://img.shields.io/badge/licen%C3%A7a-MIT-blue)](LICENSE)

</div>

---

## ✨ O que o MyControl faz

- 🎛️ **Controle completo:** setas, OK, Voltar, Home, volume, mudo, canais e ligar/desligar.
- ⌨️ **Teclado do celular:** digite buscas no YouTube e em outros apps da TV sem usar o controle físico.
- 📡 **Acha a TV sozinho:** basta estar no mesmo Wi-Fi. Se não achar, dá para digitar o IP.
- 🏠 **Várias TVs:** salve a TV do quarto, da sala e de quem você visita, e troque com um toque.
- 🔄 **Se o IP da TV mudar**, o app tenta se reconectar sozinho.
- 🔒 **Sem conta, sem anúncios, sem coleta de dados.**

## 📺 TVs compatíveis

| Marca / sistema | Situação | Como é o primeiro pareamento |
| --- | --- | --- |
| **Google TV / Android TV** (TCL, entre outras) | ✅ Testado na TCL | Digite na tela do celular o código de 6 caracteres que aparece na TV |
| **Samsung** (Tizen, de 2016 em diante) | ✅ Testado na UN50RU7100 | Aceite o aviso que aparece na TV, com o controle remoto dela |
| **LG** (webOS) | 🚧 Em desenvolvimento | - |
| **Roku** | 🚧 Em desenvolvimento | - |

Outras marcas com Google TV ou Android TV (Sony, Philips, Xiaomi, etc.) devem funcionar pelo mesmo protocolo, mas ainda não foram testadas. Se você testar, conte o resultado em [Issues](../../issues).

> ⚠️ **Importante:** o celular e a TV precisam estar na **mesma rede**. Pode ser Wi-Fi 2,4 GHz, Wi-Fi 5 GHz ou TV no cabo, desde que seja o mesmo roteador. O app **não** controla a TV com dados móveis nem de outra cidade.

---

## 📲 Como instalar

> **Abra esta página pelo celular.**

1. Toque no botão verde **INSTALAR** lá no topo. O arquivo `MyControl.apk` será baixado.
2. Abra o arquivo baixado (pela notificação ou pelo app **Arquivos** / **Downloads**).
3. O Android vai avisar que o app vem de uma fonte desconhecida. Toque em **Configurações** e ative **Permitir desta fonte** (para o navegador ou para o app de Arquivos que você usou). Depois volte e toque em **Instalar**.
4. Se o **Google Play Protect** avisar que o app não foi verificado, toque em **Mais detalhes** e depois em **Instalar mesmo assim**.
5. Abra o MyControl. Na primeira vez, o Android pede a permissão de **rede local** (ou dispositivos por perto). Toque em **Permitir**, porque sem ela o app não enxerga a TV.

<details>
<summary><b>O Android bloqueou a instalação ("desenvolvedor não verificado")?</b></summary>

<br>

Desde setembro de 2026, o Android no Brasil exige que apps instalados fora da Play Store sejam de desenvolvedores registrados no Google. O MyControl é um projeto pessoal, aberto e gratuito, e **não está registrado**. Por isso, em alguns celulares, o Android pede um passo extra, chamado **fluxo avançado**, que é feito **uma única vez**:

1. Ative o **modo desenvolvedor** nas configurações do celular.
2. Confirme que ninguém está pressionando você a instalar o app.
3. **Reinicie** o celular e autentique-se de novo.
4. Depois de uma **espera de um dia**, volte e confirme com sua digital, rosto ou PIN.
5. Escolha permitir apps de desenvolvedores não verificados (por 7 dias ou sem prazo) e, na instalação, toque em **Instalar mesmo assim**.

Os nomes dos menus mudam de uma marca de celular para outra. Os detalhes oficiais estão em [developer.android.com/developer-verification](https://developer.android.com/developer-verification).

**Ficou com dificuldade?** Peça ajuda a quem te passou o link. Eu mesmo posso ensinar o passo a passo.

</details>

---

## 🚀 Como usar

1. **Ligue a TV** e confirme que o celular está no **mesmo Wi-Fi** (ou na mesma rede do roteador).
2. Abra o MyControl. Ele mostra as TVs encontradas. Toque na sua.
3. **Primeira vez:**
   - **Google TV / Android TV:** aparece um código na TV. Digite no celular e toque em **Parear**.
   - **Samsung:** aparece um aviso na TV. Escolha **Permitir** com o controle remoto da TV.
4. Pronto! Daqui para frente o app abre direto no controle.

**Para digitar na TV:** na TV, abra o campo de busca (setas + OK) até o teclado da TV aparecer. No app, toque em **Digitar na TV**, escreva e toque em **Enviar e buscar**.

**Para trocar de TV ou adicionar outra:** toque em **Trocar TV**.

<!--
Quando adicionar os prints em docs/screenshots/, apague esta linha e a última linha deste bloco para mostrar as imagens:

## 🖼️ Telas

| Controle | Escolher a TV |
| :---: | :---: |
| <img src="docs/screenshots/controle.png" width="260" alt="Tela do controle remoto"> | <img src="docs/screenshots/tvs.png" width="260" alt="Lista de TVs encontradas"> |
-->

---

## 🛠️ Problemas comuns

<details>
<summary><b>A TV não aparece na lista</b></summary>

- Confira se a TV está **ligada** (em espera, muitas TVs somem da rede).
- Confira se o celular está no **mesmo Wi-Fi** da TV. Dados móveis sozinhos não alcançam a TV.
- Se o celular estiver com **Wi-Fi e dados móveis** ao mesmo tempo e der problema, desligue os dados móveis e tente de novo.
- Use **Digitar o IP manualmente**. O IP está nas configurações de rede da TV ou na lista de aparelhos do seu roteador.
- Aceite a permissão de **rede local** quando o app pedir. Se você negou, libere em *Configurações > Apps > MyControl > Permissões*.

</details>

<details>
<summary><b>Samsung: o aviso para permitir não aparece na TV</b></summary>

Pode haver um bloqueio salvo na TV. Procure, nas configurações dela, algo como **Geral > Gerenciador de dispositivos externos > Gerenciador de conexão de dispositivos** (o nome varia conforme o modelo). Deixe a **notificação de acesso** ativada e remova da lista qualquer aparelho bloqueado. Depois tente parear de novo.

</details>

<details>
<summary><b>Google TV: o código não aparece ou o pareamento falha</b></summary>

- Confira se a TV tem o serviço **Android TV Remote Service** (já vem na maioria das TVs) e se ele está atualizado.
- Tente de novo com a TV ligada e sem outro celular pareando ao mesmo tempo.

</details>

<details>
<summary><b>O texto que digitei não aparece na TV</b></summary>

O campo de texto precisa estar **aberto e selecionado na TV** (com o teclado da TV na tela). Alguns aplicativos da TV podem não aceitar texto vindo de fora.

</details>

<details>
<summary><b>Consigo ligar a TV pelo app?</b></summary>

O botão de ligar/desligar funciona **enquanto a TV está acessível na rede**. Ligar uma TV que está totalmente desligada depende da TV manter a rede ativa em espera, e isso varia de modelo para modelo. Está nos planos do projeto.

</details>

---

## 🔐 Privacidade e segurança

- O MyControl **não tem conta, anúncios nem telemetria**, e **não envia dados para a internet**. Toda a comunicação é entre o seu celular e a TV, dentro da sua rede.
- O nome, o IP e o código de autorização de cada TV ficam salvos **apenas no armazenamento privado do app**, no seu celular.
- As TVs usam certificados de segurança autoassinados, então o app **aceita esses certificados sem validar a identidade da TV**. Use o app em redes de confiança, como a da sua casa, e evite redes públicas.
- A permissão de **rede local** existe só para o app achar e conversar com a TV.

---

## 🗺️ Planos

- [ ] Suporte à **LG** (webOS)
- [ ] Suporte à **Roku**
- [ ] **Ligar a TV** por Wake-on-LAN
- [ ] Mais testes em outras marcas e modelos

Quer ajudar? Se você tem uma TV que o app ainda não conhece, abra uma [Issue](../../issues) com a **marca, o modelo e o ano** da TV. Isso é o que mais ajuda.

---

## 👩‍💻 Compilar a partir do código-fonte

1. Instale o [Android Studio](https://developer.android.com/studio).
2. Clone o repositório:
   ```bash
   git clone https://github.com/SEUUSUARIO/MyControl.git
   ```
3. Abra a pasta no Android Studio e aguarde o **Gradle Sync** terminar.
4. Conecte um celular Android com depuração USB ativada (ou use um emulador) e clique em **Run ▶**.

O app é escrito em **Kotlin** com **Jetpack Compose** e arquitetura MVVM. Cada marca de TV tem o seu próprio "controlador", todos atrás de uma mesma interface (`TvController`), o que facilita adicionar novas marcas.

## 🙏 Créditos e referências

O MyControl foi escrito do zero. Para entender os protocolos das TVs, foram consultadas as documentações e bibliotecas abertas da comunidade, **sem copiar código**:

- Protocolo **Android TV Remote v2**: projetos como [`androidtvremote2`](https://github.com/tronikos/androidtvremote2).
- Protocolo **Samsung Tizen (WebSocket)**: projetos como [`samsung-tv-ws-api`](https://github.com/xchwarze/samsung-tv-ws-api).
- Bibliotecas: [OkHttp](https://square.github.io/okhttp/) e [Jetpack Compose](https://developer.android.com/jetpack/compose), ambas sob licença Apache 2.0.

> O MyControl é um projeto independente e **não é afiliado** à Google, Samsung, TCL, LG, Roku nem a outras marcas citadas. Todos os nomes e marcas pertencem aos seus donos.

## 📄 Licença

Distribuído sob a licença **MIT**. Veja o arquivo [LICENSE](LICENSE). Você pode usar, copiar, modificar e compartilhar, sempre mantendo o aviso de copyright.
