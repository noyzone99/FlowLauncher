# FlowLauncher — Specifica funzionale MVP Android

**Versione della specifica:** 1.1 — 23 dicembre 2026  
**Progetto:** FlowLauncher  
**Piattaforma:** Android, launcher nativo per smartphone  
**Riferimento UX:** [FlowLauncher (demo web)](https://fluid-launcher-lab.vigilantode6.chatgpt.site/), ultima iterazione v30 del prototipo web (commit `c0dda4c`).

## 1. Visione del prodotto

FlowLauncher è un launcher Android progettato intorno alla raggiungibilità con una sola mano. Il suo obiettivo non è semplicemente mostrare le applicazioni in modo esteticamente diverso, ma cambiare il modo in cui l'utente naviga tra le applicazioni.

Su uno smartphone di grandi dimensioni è spesso difficile raggiungere con il pollice le icone disposte nelle parti alte o lontane dello schermo. Fluid separa la posizione visiva degli elementi dalla posizione fisica in cui l'utente deve muovere il dito: una piccola gesture nella zona raggiungibile della mano permette di esplorare una struttura ad albero estesa sul display.

L'elemento distintivo si chiama **Flow**: un sistema radiale e gerarchico di applicazioni e cartelle, esplorabile attraverso gesture circolari e radiali, calibrate sulla mano, sulla presa e sul dispositivo dell'utente.

Il launcher mantiene comunque gli elementi familiari di Android:

- una Home con widget e applicazioni preferite;
- cartelle tradizionali nella Home;
- una lista completa delle applicazioni, con ricerca alfabetica e testuale;
- drag and drop, pressione prolungata, feedback visivo e tattile;
- un'interfaccia coerente con Material Design 3.

### 1.1 Obiettivo dell'MVP

Realizzare un launcher Android usabile quotidianamente come schermata Home predefinita, non una semplice demo del grafo. L'MVP deve comprendere il Flow completo, la calibratura guidata, la gestione delle applicazioni, dei widget e delle cartelle, le impostazioni e la persistenza locale.

Il prototipo web è il riferimento di interazione e composizione grafica. I contenuti simulati, le misure CSS in pixel, le app di esempio e l'implementazione web non sono vincoli della versione nativa.

### 1.2 Principi non negoziabili

1. **One hand first:** tutte le funzioni di navigazione ordinaria devono essere raggiungibili dalla zona naturale del pollice.
2. **Una sola Home:** niente pagine Home orizzontali da scorrere.
3. **Navigazione prima della decorazione:** il Flow è il centro del prodotto; widget e preferiti lo completano.
4. **Gesture adattive, non zone rigide:** un'unica area calibrata deve riconoscere l'intenzione geometrica del movimento.
5. **Continuità del gesto:** si può percorrere più livelli e lanciare un'app senza staccare il dito; è altrettanto possibile interrompere la sequenza e riprenderla con un nuovo gesto.
6. **Transizioni collegate al dito:** prima del punto di conferma le animazioni seguono il progresso reale e sono reversibili.
7. **Stabilità:** passare tra applicazioni dello stesso livello deve essere semplice; cambiare livello deve richiedere un'intenzione radiale riconoscibile.
8. **Personalizzazione senza complicazioni:** cartelle, rami, preferiti, widget e gesture sono configurabili, ma il comportamento di base deve essere immediatamente comprensibile.
9. **Modello familiare dove serve:** l'editing riprende le convenzioni native di Android, senza introdurre pulsanti di riordino o handle superflui.
10. **Indipendenza dalla dimensione dello schermo:** adattare UI e gesture a viewport, densità, inset e portata reale del pollice; evitare limiti arbitrariamente piccoli.

### 1.3 Terminologia

| Termine | Definizione |
|---|---|
| Home | Unica schermata principale, con widget, preferiti e accessi al Flow e alla lista completa. |
| Flow | Navigazione ad albero di scorciatoie verso app, organizzate in rami personalizzati. |
| Origine Flow | Indicatore grafico ramificato nell'angolo inferiore della mano selezionata. |
| Livello | Insieme di elementi fratelli attualmente esplorabile nel Flow. |
| Ramo | Cartella interna al Flow, contenente app e/o altri rami. |
| Foglia | Elemento finale del Flow che avvia un'app. |
| Preferito | App o cartella indipendente del sistema Home, visibile direttamente nella Home. |
| Area gesto | Unica regione di riconoscimento attorno allo spigolo inferiore selezionato. |
| Drawer | Lista completa delle app installate. |
| Recenti | Scorciatoie delle ultime app effettivamente aperte tramite il launcher. |

Il termine workflow identifica qui un percorso personalizzato di navigazione (ad esempio Lavoro → Documenti → Word), non una sequenza di azioni automatiche eseguite dal sistema.

## 2. Struttura dell'esperienza

L'app deve gestire questi stati principali:

- Home normale;
- Home in modalità modifica preferiti;
- Home in modalità modifica widget;
- cartella Home aperta, eventualmente con sottocartelle;
- Flow aperto, con percorso attivo e selezione del livello;
- transizione interattiva Home/Flow, apertura o chiusura di un ramo;
- lista delle app, ricerca e indice alfabetico;
- impostazioni del launcher;
- editor Home, editor Flow, selettori di app e widget;
- wizard di calibrazione e prova gesture;
- avvio di un'app Android e successivo ritorno alla Home.

Le superfici modali e gli editor devono avere una gerarchia di ritorno prevedibile. La pressione di Indietro chiude prima l'elemento sovrapposto o il livello corrente, quindi ritorna alla Home. L'azione Home del sistema deve riportare alla schermata principale ordinaria; non deve lasciare una gesture in attesa, un'animazione bloccata o un trascinamento incompleto.

## 3. Home

### 3.1 Layout

La Home è una schermata unica, bilanciata e non scorrevole, composta da tre regioni:

- **Parte superiore:** area widget, con composizione modificabile.
- **Parte inferiore:** fino a otto preferiti disposti a raggera attorno all'origine del Flow.
- **Bordo inferiore:** indicatore del Flow nell'angolo selezionato e affordance discreta per aprire tutte le app.

Non sono presenti app recenti nella Home normale, titoli come “Preferiti”, barre tecniche di debug o pulsanti “Calibra”.

La posizione degli elementi deve considerare la barra di stato, la navigazione di sistema, eventuali cutout, le dimensioni effettive del display e la dimensione del testo. La Home non deve riprodurre le barre di sistema simulate nella demo: orario di sistema, segnale e indicatori appartengono ad Android.

### 3.2 Preferiti

- Massimo **8 elementi di primo livello**: applicazioni oppure cartelle Home.
- Le icone sono leggermente più grandi rispetto alle icone secondarie del Flow, con nome leggibile e troncamento controllato.
- La disposizione segue archi concentrici, con distribuzione uniforme lungo la lunghezza dell'arco, non una griglia o una scala irregolare. Con otto elementi, la composizione di riferimento è su due archi (tre elementi interni e cinque esterni).
- Le posizioni vengono ricalcolate in funzione dello spazio utile, del numero di elementi e del lato dominante.
- Nessun elemento deve collidere con widget, indicatore Flow, altre icone o bordi dello schermo.
- Tap su app: avvio dell'app.
- Tap su cartella: apertura di una cartella Home tradizionale, non navigazione nel Flow.

L'ordine dei preferiti viene scelto dall'utente. Il launcher può proporre una configurazione iniziale usando app effettivamente installate, ma non deve mostrare applicazioni inesistenti come se fossero installate.

### 3.3 Cartelle della Home

Le cartelle Home sono entità autonome rispetto ai rami Flow. Possono contenere app e sottocartelle; non esiste un collegamento reciproco tra i due alberi.

Una cartella si apre come un normale pannello di cartella Android, con nome, icone disposte in una griglia leggibile e contenuto eventualmente scorrevole. La demo usa tre colonne: nella versione nativa il numero di colonne può adattarsi allo spazio. La miniatura della cartella mostra un'anteprima di alcune icone dei contenuti.

- Tap su una sottocartella: apre il livello successivo della cartella.
- Indietro: ritorna alla cartella precedente oppure chiude il pannello.
- Tap su un'app: avvia l'app reale e chiude i pannelli Home.
- La pressione prolungata e le impostazioni permettono di modificare nome, ordine e contenuto.
- Le cartelle possono avere più livelli, senza un limite di profondità imposto dal layout radiale.
- La capacità di una cartella Home non è vincolata al limite dei sei elementi del Flow.

**Creazione:** non esiste un pulsante “Crea cartella”. Una cartella nasce trascinando una scorciatoia di app sopra un'altra scorciatoia di app. È possibile trascinare app in cartelle esistenti, e cartelle in altre cartelle, purché non si creino cicli.

### 3.4 Widget

La parte superiore offre spazio per widget reali del sistema e, se utili, widget integrati nel launcher. Clock/data, meteo, calendario e musica costituiscono la composizione esemplificativa del prototipo. Non sono quattro integrazioni simulate obbligatorie: l'app nativa deve ospitare i widget disponibili sul dispositivo o utilizzare dati reali, con consenso e disponibilità del provider.

Layout di riferimento della demo:

| Widget | Dimensione logica | Posizione iniziale indicativa |
|---|---|---|
| Ora e data | 4 × 2 | In alto |
| Meteo | 2 × 2 | Sotto l'orologio, a sinistra |
| Calendario | 2 × 2 | Sotto l'orologio, a destra |
| Musica | 4 × 1 | Sotto i due widget |

Questa griglia logica (4 × 5 nel prototipo) serve a descrivere composizione e occupazione, non a fissare la dimensione in pixel. Si riserva sempre un'area utile per preferiti e Flow. In assenza di un provider o di autorizzazione, il widget non deve inventare informazioni; può mostrare uno stato di configurazione o essere sostituito.

**Modifica widget:**

1. Pressione prolungata su un widget o accesso alla modalità di modifica dalla Home.
2. Pannello di azioni in basso: aggiungere widget, rimuovere quello selezionato, terminare la modifica.
3. Scelta dal catalogo dei widget disponibili, inclusa eventuale configurazione del provider.
4. Trascinamento del widget con anteprima della posizione e spostamento coerente degli altri widget.
5. Ridimensionamento tramite bordi/handle del widget selezionato, nella misura consentita dal provider.
6. Rispetto della griglia, delle dimensioni minime e dello spazio disponibile. Nessuna sovrapposizione con altri widget o con la regione inferiore.
7. Rilascio per confermare; annullamento della gesture per ripristinare lo stato precedente.

I widget devono essere interattivi e aggiornati secondo le possibilità del loro provider. Rimozione del widget significa rimozione dell'istanza ospitata, non disinstallazione dell'app. L'editor widget non deve competere con l'editor preferiti o con le gesture del Flow.

## 4. Flow — struttura e rappresentazione

### 4.1 Albero personalizzato

Il Flow contiene un albero ordinato di nodi. Ogni nodo può essere:

- un'app direttamente avviabile (foglia);
- un ramo rinominabile, con app e/o rami figli.

Ogni livello, inclusa la radice, contiene al massimo **6 elementi**, come nel prototipo. L'albero può avere livelli successivi di sottorami. Non è previsto un limite di profondità funzionale basso: il modello dati supporta ricorsione, gestione del percorso e protezione dai cicli.

Esempio puramente illustrativo, da adattare alle app presenti sul dispositivo:

```text
Flow
├── Lavoro
│   ├── Teams
│   ├── Outlook
│   ├── GitHub
│   ├── ChatGPT
│   ├── Documenti
│   │   ├── Drive
│   │   ├── Word
│   │   └── Fogli
│   └── Slack
├── Persone
│   ├── WhatsApp
│   ├── Telegram
│   ├── Telefono
│   ├── Gmail
│   ├── Messaggi
│   └── Contatti
├── Svago
│   ├── Spotify
│   ├── YouTube
│   ├── Netflix
│   ├── Giochi
│   │   ├── Minecraft
│   │   └── altri giochi installati
│   └── Social
│       ├── Instagram
│       └── altri social installati
├── Mobilità
├── Strumenti
└── Quotidiano
```

I nomi, l'ordine e il contenuto sono personalizzabili. Anche una singola app può essere presente alla radice. Gli eventuali modelli iniziali non vincolano l'utente. La presenza di WhatsApp sia nel Flow sia tra i preferiti è legittima: ogni scorciatoia è indipendente.

### 4.2 Origine del Flow

L'origine non è un normale FAB circolare con un simbolo generico: è un indicatore grafico ramificato, inclinato verso l'area in cui appariranno i rami. Si trova nello spigolo inferiore destro per destrimani e sinistro per mancini, con rispetto degli inset di sistema.

Nella Home comunica visivamente che un movimento verso l'esterno apre un grafo. Il gesto e il tap rappresentano due accessi allo stesso sistema.

Nel Flow aperto non deve comparire la vecchia spunta verde di conferma né un bordo di conferma dedicato. Il riconoscimento del tap e delle gesture continua a funzionare anche senza un pulsante visibile. Niente puntatore volante e niente rappresentazione delle aree/raggi calibrati durante l'uso ordinario.

### 4.3 Layout radiale

- Ogni livello attivo dispone le app e i rami lungo un arco, con spaziatura uniforme e sufficiente per icone e nomi.
- Per la mano destra, l'elemento a destra è più in alto; gli altri scendono progressivamente verso sinistra. Per la mano sinistra la composizione è specchiata.
- Gli elementi non sono disposti a gradini ortogonali. Il layout visivo può usare archi ellittici per adattarsi al rapporto del display.
- Le connessioni sono curve lisce (ad esempio Bézier cubiche), con tangenti coerenti e terminazione prima delle icone. Non sovrappongono le icone e non diventano spigoli al crescere della profondità.
- Una selezione è segnalata direttamente sul nodo e sulla relativa connessione, con variazioni di colore, enfasi e feedback tattile discreto.
- Durante la navigazione, il contesto del ramo precedente può rimanere visibile in forma compatta e attenuata, ma solo il livello corrente è selezionabile.
- Non è necessario mostrare contemporaneamente tutti i livelli dell'intero albero: la vista è centrata sul percorso attivo e sui suoi figli.
- Il layout visivo non coincide con l'area fisicamente raggiungibile dal pollice. Un'app visivamente lontana o molto alta deve essere selezionabile senza toccarne la posizione.

### 4.4 Navigazione gerarchica

All'interno di un livello l'utente scorre liberamente tra tutti gli elementi fratelli. Non occorre ritornare all'origine per cambiare applicazione nello stesso livello.

Per passare a un ramo appartenente a un diverso genitore, invece, l'utente risale intenzionalmente al livello comune tramite gesture verso l'interno; seleziona il ramo desiderato; poi lo apre. Non è permesso passare involontariamente da un sottoramo al sottoramo di un genitore adiacente con un semplice piccolo movimento laterale.

Questa scelta risolve i problemi delle iterazioni iniziali: instabilità tra rami, colonne irraggiungibili e attivazioni provocate da piccoli movimenti di selezione.

## 5. Motore delle gesture

### 5.1 Area di interazione unica

L'area di interazione è una regione radiale adattiva con centro fisso nello **spigolo inferiore del lato configurato**. Il punto fisico di riferimento deve considerare gli inset utili; è distinto dall'eventuale centro grafico dell'indicatore.

Il raggio e i parametri di riconoscimento derivano dalla calibrazione. Non esistono più tre aree separate per apertura/chiusura, selezione e tap, come nelle versioni precedenti del prototipo. L'utente non deve raggiungere una fascia stretta obbligatoria per cambiare tipo di gesto.

L'area deve poter sfruttare, quando la mano lo richiede, tutto lo spazio utile dello schermo. Nessun limite fisso equivalente ai precedenti 136 px. La regione di riconoscimento non deve però intercettare indiscriminatamente il drawer, i widget, i tasti o la navigazione del sistema: l'arbitraggio dipende dallo stato e dal contesto in cui nasce il gesto.

### 5.2 Vocabolario dei gesti

| Gesto | Home | Flow aperto |
|---|---|---|
| Tap sull'origine o nell'area di conferma pertinente | Apre il Flow sull'origine | Conferma l'elemento selezionato |
| Slide radiale verso l'esterno dall'angolo | Apre il primo livello | Apre un ramo oppure prepara il lancio della foglia |
| Movimento lungo l'arco | Non attiva il Flow da solo | Scorre gli elementi dello stesso livello |
| Slide radiale verso l'interno | Nessuna azione Flow | Chiude un livello; alla radice ritorna alla Home |
| Rilascio | Conclude o annulla la transizione in corso | Conferma solo un lancio app preparato; altrimenti mantiene lo stato raggiunto |
| Tap diretto su un nodo | — | Apre direttamente ramo o app come alternativa accessibile |

La gesture di slide verso l'alto, nel contesto dell'area Flow, deve essere interpretata come movimento verso l'esterno quando coerente con la geometria del gesto. Non si tratta di una semplice soglia verticale globale.

**Il requisito non è tenere sempre premuto:** ogni gesture può iniziare dopo avere sollevato il dito. Il motore deve inoltre supportare un'unica sequenza continuativa comprendente più aperture, selezioni, cambi di direzione e l'avvio finale dell'app.

### 5.3 Riconoscimento in coordinate polari

Il modello del prototipo distingue la componente radiale dalla componente tangenziale del movimento rispetto all'origine. È il modello da preservare nella versione nativa.

Sia `C = (cx, cy)` lo spigolo inferiore attivo, con coordinate del display orientate verso il basso:

```text
dx = x - cx
up = cy - y
r = sqrt(dx² + up²)
θ = atan2(dx, up)

spostamento radiale = Δr
spostamento tangenziale ≈ r_medio × Δθ
```

Con questa convenzione, l'arco destro ricade principalmente tra −90° e 0°, quello sinistro tra 0° e +90°. Internamente può essere normalizzato e specchiato, mantenendo lo stesso significato dei movimenti per entrambe le mani.

Il riconoscitore analizza una finestra di campioni della traiettoria: direzione, percorso radiale netto, percorso tangenziale accumulato, variazione angolare, jitter, velocità e durata quando utile. Non valuta soltanto lo spostamento orizzontale o verticale.

- **Prevalenza tangenziale:** scelta degli elementi fratelli nell'arco.
- **Prevalenza radiale positiva:** avanzamento/apertura.
- **Prevalenza radiale negativa:** ritorno/chiusura.
- **Movimento ambiguo:** continuare la selezione o attendere maggiore evidenza, senza aprire accidentalmente un ramo.
- **Movimento sotto la tolleranza:** trattare come tap o assenza di gesto, in funzione della durata e del contesto.

### 5.4 Amplificazione della selezione

Lo spostamento fisico lungo l'arco della mano viene mappato sull'intero livello logico, dal primo all'ultimo elemento. La posizione visiva dei nodi non determina quanto lontano il pollice debba spostarsi.

Il motore usa il tratto tangenziale comodo rilevato dal wizard e il numero di elementi del livello. Una possibile formulazione, presente concettualmente nella demo, è:

```text
passo = max(passo_minimo, corsa_tangenziale_calibrata / (N - 1))
indice = arrotonda_e_limita(indice_iniziale + accumulo_tangenziale / passo, 0, N - 1)
```

Con un solo elemento, l'indice resta zero. La polarità del movimento viene normalizzata in base alla mano e all'ordine della raggera.

Occorre mantenere un filtro minimo contro il tremolio ma non costruire una barriera che renda impossibile raggiungere il primo o l'ultimo elemento. L'apertura della radice e la scelta tra i suoi rami devono essere particolarmente leggere; la protezione più forte riguarda il cambio di livello, non la selezione tra fratelli.

### 5.5 Apertura del Flow e dei sottorami

1. Il dito parte dall'area di origine Home e si muove verso l'esterno.
2. La Home passa progressivamente al Flow in tempo reale, in funzione della corsa radiale.
3. Se il dito torna indietro prima della conferma, anche l'animazione torna indietro.
4. Raggiunta la soglia di apertura, il livello viene attivato.
5. La direzione angolare del movimento permette di inizializzare la selezione del livello in modo coerente con il gesto.
6. Selezionato un ramo, un altro slide verso l'esterno apre il sottolivello con lo stesso principio.
7. Il ramo si apre al raggiungimento della soglia **anche se il dito è ancora premuto**.
8. Si può proseguire immediatamente con una gesture tangenziale nel nuovo livello.

Un tap sull'origine inizializza una selezione ragionevole (centrale quando appropriato); un'apertura radiale può invece far corrispondere l'angolo del movimento alla posizione nell'arco. Un tap sul ramo apre allo stesso modo del gesto radiale, senza richiedere il passaggio attraverso il genitore.

### 5.6 Ritorno verso l'interno

Uno slide verso l'origine chiude il livello corrente e torna al genitore. Alla radice chiude il Flow e ripristina la Home. Quando si risale, il ramo da cui si proviene rimane selezionato nella raggera del genitore, così l'utente ritrova il contesto e può spostarsi sul ramo vicino.

La chiusura deve essere animata e reversibile prima del superamento della soglia. Rilasciando prima di completarla si torna allo stato stabile precedente.

### 5.7 Apertura delle applicazioni: solo al rilascio

**Differenza essenziale tra ramo e app.**

- Un ramo aperto per slide entra immediatamente nel livello figlio al raggiungimento della soglia, senza attendere il rilascio.
- Una foglia selezionata per slide verso l'esterno viene invece solamente **armata** per l'avvio.
- Il lancio dell'app avviene solo quando l'utente rilascia il dito e l'intenzione di avvio è ancora valida.
- Se il movimento viene invertito prima del rilascio oppure annullato dal sistema, il lancio viene disarmato e l'app non si apre.
- Il tap conferma l'app al termine di un tap valido; il tap su un ramo continua ad aprire il ramo.
- Eventuali callback duplicate o rilascio dopo l'apertura di un ramo non devono provocare un secondo avvio o l'avvio automatico di un figlio.

L'utente deve distinguere con un feedback visivo sul nodo e, se abilitato, tattile una foglia pronta al lancio. Non si reintroduce una spunta verde nella parte bassa.

### 5.8 Stabilità e continuità

Il riconoscitore deve essere una macchina a stati, con soglie, tolleranze e isteresi:

- dopo una selezione circolare, un piccolo drift radiale non deve aprire un ramo;
- l'avanzamento e il ritorno richiedono un tratto radiale intenzionale, relativamente più evidente del movimento di selezione;
- dopo un cambio di livello, la stessa corsa radiale non deve generare in cascata aperture multiple; occorre una nuova intenzione riconosciuta (per esempio un tratto tangenziale seguito da uno slide, o cambio di direzione);
- quando il dito è vicino al limite della zona raggiungibile, la corsa radiale richiesta si adatta allo spazio residuo, conservando una soglia minima di intenzionalità;
- durante un'unica pressione si possono concatenare selezione → apertura → selezione → apertura → selezione → lancio;
- se una gesture viene interrotta da una notifica, cambio finestra, perdita del focus o evento di annullamento, non si autorizzano azioni residue;
- le animazioni e gli stati logici devono essere reversibili prima della conferma e coerenti dopo la conferma.

Esempio pratico: l'utente seleziona “Lavoro”, apre il ramo, scorre fino a “Documenti”, apre il sottoramo, seleziona Word, esegue un ultimo slide e rilascia. Word si apre solo con quest'ultimo rilascio.

## 6. Calibrazione guidata

### 6.1 Scopo e primo avvio

La configurazione del Flow non deve chiedere all'utente di calcolare raggi o spessori. Al primo avvio viene proposto un wizard che impara direttamente dalla naturale escursione del pollice sul suo telefono.

L'utente inizia scegliendo **mano destra o mano sinistra**. L'interfaccia, le curve, l'area di riconoscimento e gli elementi allineati all'origine vengono adattati di conseguenza.

Il wizard deve essere accessibile successivamente dalle impostazioni, non tramite un pulsante sulla Home. Deve essere possibile ripeterlo quando si cambia dispositivo, mano o modo di impugnare il telefono.

### 6.2 Passaggi

| Fase | Istruzione rivolta all'utente | Dato da apprendere |
|---|---|---|
| 1 — Mano | Scegli la mano con cui tieni normalmente il telefono. | Origine e verso del layout. |
| 2 — Apertura | Fai uno slide verso l'esterno con un movimento naturale del pollice. | Escursione radiale positiva e intenzione. |
| 3 — Selezione | Muovi il pollice lungo l'arco naturale per scorrere gli elementi. | Corsa tangenziale e intervallo angolare raggiungibile. |
| 4 — Chiusura | Riporta il pollice verso l'angolo con uno slide naturale. | Escursione radiale negativa. |
| 5 — Tap | Tocca comodamente l'area per confermare un elemento. | Posizione e tolleranza del tap. |
| 6 — Prova | Esplora un Flow di prova, con almeno un sottoramo e un'app. | Validazione pratica della calibrazione. |

L'utente può registrare **da 1 fino a 10 gesture valide per ogni tipo**, acquisendo diversi esempi del suo movimento reale. Deve poter vedere il numero di campioni accettati, rifare un gesto, annullare l'ultimo campione, tornare indietro o ricominciare. I movimenti chiaramente incompatibili con l'esercizio vengono scartati con un'indicazione semplice.

Durante il wizard sono permessi una traccia del dito, guide grafiche, rappresentazioni indicative della portata e suggerimenti; questi strumenti non devono comparire nell'utilizzo normale del Flow.

Non si chiede all'utente di allungare il pollice in modo forzato: i parametri devono descrivere il movimento confortevole.

### 6.3 Parametri appresi

La calibrazione produce un profilo locale contenente almeno:

- lato dominante;
- raggio o portata radiale confortevole, con margini adattivi;
- corsa caratteristica dello slide verso l'esterno e verso l'interno;
- corsa tangenziale di selezione;
- angolo minimo e massimo raggiungibili;
- soglia di intent, tolleranza al rumore e sensibilità;
- tolleranza del tap;
- rapporto di prevalenza radiale/tangenziale;
- versione del modello di calibrazione e contesto dimensionale necessario per adattarlo a cambi di display.

I campioni sono aggregati **per singola gesture**, evitando che una gesture campionata più frequentemente pesi artificialmente di più sulla media.

Il modello deterministico del prototipo usa medie delle escursioni registrate e margini per ottenere portata, corsa di slide e corsa tangenziale. Come riferimento implementativo, la corsa radiale utile è circa il 72% della minore tra le escursioni medie di apertura e chiusura; quella tangenziale circa l'80% della corsa media lungo l'arco. Il raggio considera le escursioni raccolte e un margine; l'intervallo angolare include un piccolo margine di sicurezza. Soglie minime, filtri e rapporti devono essere tarati nell'app nativa, non copiati come pixel CSS.

Quando la portata residua è minore della corsa standard, il motore riduce la soglia richiesta compatibilmente con la rilevazione di un gesto intenzionale. La corsa di selezione va normalizzata anche a seconda del numero di elementi.

### 6.4 Default e adattamento

La prima configurazione deve essere utilizzabile anche se l'utente rinvia il wizard: in tal caso si usa un profilo iniziale ragionevole e ridimensionato al dispositivo, facilmente sostituibile.

Nel corso del prototipo sono stati scelti valori personali sul Motorola Edge 50 Neo (raggio apertura/chiusura 153 px, spessore 206 px; selezione 342 px e 152 px; tap 415 px; slide 64 px). Sono **riferimenti storici della precedente interfaccia a fasce**, non cinque slider da reintrodurre. L'ultima architettura è a regione unica, con profilo di default derivato dalla portata e dalle corse apprese. I valori assoluti della demo non vanno trasferiti come dp o pixel fisici Android.

Non è richiesto un modello di machine learning remoto: adattivo significa che il riconoscimento utilizza la forma del movimento e il profilo calibrato dell'utente. Non deve registrare o inviare in background le gesture. Il nuovo profilo viene salvato solo al completamento/conferma del wizard; annullando si mantiene quello precedente.

## 7. Lista completa delle applicazioni

Il Flow non sostituisce la possibilità di cercare qualsiasi applicazione installata. La lista completa serve anche per app poco frequenti o non ancora organizzate.

### 7.1 Apertura e contenuto

Dalla Home, uno slide verso l'alto nella zona centrale/bassa apre il drawer. L'origine laterale del Flow ha la propria precedenza per le gesture che vi iniziano. Un indicatore discreto “Tutte le app” offre anche un accesso tramite tap.

Il drawer presenta:

- tutte le attività avviabili disponibili per l'utente, tramite il catalogo Android;
- icona originale dell'applicazione e nome localizzato;
- elenco ordinato alfabeticamente e raggruppato per iniziale;
- barra di ricerca facilmente raggiungibile in basso;
- eventuale indice alfabetico laterale;
- scrolling normale e inerziale dell'elenco.

La selezione di un'app la avvia realmente. Le app non installate non compaiono nella lista; eventuali profili o app soggetti a restrizioni seguono le regole di accesso del sistema.

### 7.2 Ricerca

La ricerca testuale filtra in tempo reale le app disponibili. La corrispondenza deve essere almeno per nome, senza distinzione tra maiuscole e minuscole e con gestione coerente degli accenti.

Nelle impostazioni l'utente può scegliere se mostrare automaticamente la tastiera quando apre il drawer con lo slide verso l'alto. Se disattivata, il drawer si apre senza tastiera; un tap sulla ricerca la apre normalmente. La ricerca si azzera a una nuova apertura ordinaria del drawer.

Un risultato vuoto mostra un'indicazione pratica, non app suggerite o inesistenti. L'interfaccia si adatta alla tastiera senza rendere irraggiungibile il campo, la selezione o l'azione Indietro.

### 7.3 Indice alfabetico laterale

È possibile abilitare l'indice A–Z sul lato dominante configurato (destra o sinistra, a specchio). L'utente trascina il pollice sulle lettere per posizionarsi alla relativa sezione, senza dover raggiungere tutte le righe dell'elenco.

- Aggiornamento immediato durante il trascinamento.
- Evidenza della lettera selezionata, con feedback tattile discreto quando previsto.
- Gestione delle lettere senza risultati: saltare alla sezione disponibile appropriata o renderle inattive.
- Nessuna attivazione di app durante lo slide sull'indice.
- Indice disattivabile dalle impostazioni.

Questo sistema costituisce una modalità alternativa di accesso alfabetico, con una propria interfaccia Material 3 coerente con Fluid.

### 7.4 Chiusura interattiva

Scorrendo verso il basso, finché l'elenco non è all'inizio si esegue il normale scrolling. Una volta raggiunta la prima app, un ulteriore trascinamento verso il basso trasferisce il movimento al pannello del drawer.

Il drawer segue la posizione del dito in tempo reale e torna alla Home con una transizione continua. Se l'utente inverte il movimento, il pannello torna verso l'alto; quando è completamente aperto, lo scrolling dell'elenco riprende. Al rilascio si completa la chiusura solo se è stata superata una soglia di distanza/velocità adeguata; in caso contrario il pannello torna aperto.

L'azione Indietro deve poter chiudere tastiera e drawer secondo il livello di interazione corrente. L'overscroll e il rilascio non devono avviare accidentalmente un'app.

## 8. App recenti

Le ultime app aperte sono un accesso complementare del Flow, non una seconda dock nella Home.

- Visibili **solo quando il Flow è aperto**.
- Massimo **5 applicazioni distinte**, ordinate per utilizzo più recente.
- Allineate lungo il bordo inferiore accanto all'origine del Flow: per la mano destra, a destra, con la più recente in prossimità dell'origine; layout specchiato per la mano sinistra.
- Le icone sono leggermente più grandi rispetto alle prime versioni del prototipo, con area di tap comoda e senza sovrapposizioni.
- Icona delle impostazioni del launcher accanto alle recenti, distinta da un separatore verticale.
- Tap su una recente: avvio dell'app.
- Tap sull'icona impostazioni: apertura delle impostazioni di Fluid.
- Nessuna spunta verde nel footer del Flow.

Quando una app già presente viene aperta nuovamente viene portata al primo posto; oltre cinque elementi si elimina il meno recente. Un lancio fallito non deve aggiungere l'app. Le app disinstallate non devono restare utilizzabili nella cronologia.

**Perimetro MVP proposto:** “recente” indica l'app aperta attraverso Fluid (Flow, Home, cartella, drawer o recente; eventuali avvii di widget sono inclusi se rilevabili in modo affidabile). Non è necessario leggere l'intera cronologia di utilizzo del dispositivo o sostituire la schermata Multitasking di Android. Il tracciamento di app aperte al di fuori del launcher sarebbe una funzione distinta, da decidere in seguito.

## 9. Personalizzazione e modifica

### 9.1 Regole comuni

La gestione dei contenuti non deve sembrare un pannello amministrativo. Per le app si usano le convenzioni di un normale launcher Android:

- pressione prolungata per accedere alla modifica;
- icone che si muovono realmente con il dito;
- riordinamento visibile delle altre icone;
- creazione di cartelle mediante sovrapposizione delle app;
- piccolo controllo “−” nell'angolo dell'icona quando è in modalità modifica;
- selettore grafico di app con ricerca;
- possibilità di rinominare e aprire cartelle;
- azione chiara per terminare la modifica.

Non si aggiungono frecce per spostare a destra/sinistra, handle dedicati sulle app, pulsanti “Crea cartella”, duplicazioni di comandi o istruzioni fuori contesto.

### 9.2 Dalla Home

La pressione prolungata sull'area Home o su un preferito abilita la modifica. Un pannello contestuale o di gestione offre l'accesso alla sostituzione/aggiunta di app, alla modifica o rinomina della cartella e alla rimozione dalla Home.

Le impostazioni del launcher permettono di accedere alla stessa gestione grafica dei preferiti e alle cartelle Home. L'aggiunta può avvenire scegliendo un'app installata o una cartella Home esistente; non si possono aggiungere alla Home riferimenti ai rami Flow.

Se sono già presenti 8 preferiti si può sostituire o rimuovere un elemento, oppure raggruppare app già presenti per liberare uno slot. Non è possibile superare il limite di elementi di primo livello attraverso un drop.

### 9.3 Editor del Flow

L'editor è accessibile dal menu del launcher. Deve permettere di navigare la radice e i rami tramite una struttura visuale coerente, con percorso o titolo della cartella corrente e azione di ritorno.

L'utente può:

1. Aggiungere una o più app tramite selettore.
2. Riordinare le app e i rami.
3. Creare un ramo trascinando una app sopra un'altra app dello stesso livello.
4. Rinominare un ramo, aprirlo e modificarne il contenuto.
5. Aggiungere app a un ramo esistente tramite drag and drop.
6. Inserire un ramo all'interno di un altro, eventualmente creando sottorami a più livelli.
7. Riportare una app o un ramo al livello superiore tramite una destinazione contestuale durante il trascinamento.
8. Rimuovere una scorciatoia o un ramo senza disinstallare alcuna app Android.

Non esistono pulsanti “Crea ramo” o “Crea cartella”. Anche alla radice un nuovo ramo nasce dal raggruppamento di due app. L'editor applica il limite di sei elementi a ogni livello, compresi inserimenti da un livello differente. Se la destinazione è piena, non è consentito il rilascio che ne supererebbe la capacità.

Home e Flow utilizzano lo stesso modello di interazione grafica, ma dati e cartelle separati. La modifica di una struttura non deve alterare l'altra.

### 9.4 Drag and drop — comportamento dettagliato

Questa parte è centrale perché le prime implementazioni della demo rendevano difficile la creazione delle cartelle: l'icona target si spostava proprio nel momento in cui l'utente tentava di sovrapporle.

**Stato iniziale.** Una pressione prolungata avvia la modalità di trascinamento. Il launcher conserva l'ordine iniziale, mostra l'icona trascinata sopra il contenuto e attenua la posizione di origine. L'oggetto trascinato segue il dito senza salto brusco.

**Due tipi di destinazione:**

| Destinazione | Effetto |
|---|---|
| Area centrale di circa il **90% dell'icona target** | Potenziale raggruppamento (due app) o inserimento in cartella esistente. |
| Spazi tra le icone, all'esterno delle aree centrali | Potenziale riordinamento. |

Le aree sono relative alla posizione reale dell'icona renderizzata, non all'intera cella del layout o alla posizione precedente all'animazione.

Il riordinamento avviene solo dopo una breve permanenza nella destinazione di inserimento (riferimento del prototipo: circa 180 ms, da verificare su Android). Questo evita che il semplice passaggio attraverso il contenuto lo faccia cambiare di continuo. Quando l'inserimento viene riconosciuto, le icone vicine si spostano animate per liberare spazio e mostrare il nuovo ordine.

Entrando nel centro dell'icona target, se il raggruppamento è valido, quest'ultima rimane stabile. Il sistema evidenzia l'area, segnala la possibilità di creare/riempire la cartella e sospende il riordinamento concorrente. **Il target non deve sgusciare via.** Lo spostamento già effettuato non deve trasformarsi automaticamente in un raggruppamento per il solo fatto che le icone si siano mosse sotto un dito fermo; il passaggio a un nuovo intento deve dipendere dal movimento e dalla permanenza coerente.

Al rilascio viene confermata una sola operazione: inserimento in posizione, creazione di una cartella, inserimento in cartella esistente, spostamento di livello o annullamento. Un drop invalido torna allo stato precedente senza perdita di contenuto. L'annullamento del sistema ripristina lo snapshot dell'ordine iniziale.

### 9.5 Regole delle cartelle

| Sorgente | Destinazione | Comportamento |
|---|---|---|
| App | App | Crea una nuova cartella con le due app. |
| App | Cartella | Aggiunge l'app alla cartella. |
| Cartella | Cartella | Inserisce la prima cartella nella seconda come sottocartella, non appiattisce i contenuti. |
| Cartella | App | Non crea automaticamente una cartella contenitore; si può riordinare tramite gli spazi. |
| App o cartella | Spazio di inserimento | Modifica l'ordine. |
| App o cartella annidata | Destinazione livello superiore | Sposta l'elemento se la destinazione ha capacità. |
| Cartella | Se stessa o propria discendente | Operazione vietata. |

Non si duplicano inutilmente le stesse app all'interno dello stesso contenitore. La stessa app può essere presente in contenitori differenti o in entrambe le strutture, Home e Flow. Un trasferimento verso una destinazione che contiene già la stessa app deve essere gestito senza creare doppioni o eliminare l'app dal dispositivo.

Le cartelle appena create ricevono un nome predefinito modificabile. L'utente può rinominarle selezionandole nell'editor. Una cartella svuotata resta modificabile fino alla rimozione esplicita, come nel modello del prototipo; non si distrugge automaticamente un intero percorso mentre l'utente riordina.

**Protezione dai cambiamenti distruttivi:** è consigliato un annullamento immediato per la rimozione di nodi e, per la rimozione di un ramo con contenuti o il reset della configurazione, conferma esplicita o ripristino. Si rimuovono soltanto i riferimenti interni al launcher.

## 10. Impostazioni

Le impostazioni devono usare una struttura Material 3 organizzata per argomento, accessibile dal Flow e tramite i normali accessi di gestione Home. L'editor non deve essere nascosto dietro una sequenza complessa di menu.

| Sezione | Contenuto |
|---|---|
| Home | Gestione degli 8 preferiti, delle cartelle Home e dei widget. |
| Flow | Editor della struttura, ordine e contenuti; area di prova del Flow. |
| Gesture e mano | Profilo di calibrazione, wizard, scelta destra/sinistra, possibilità di riprovare la configurazione. |
| Tutte le app | Apertura automatica della tastiera su slide; abilitazione indice alfabetico laterale. |
| Aspetto | Tema Material 3, modalità chiara/scura e palette disponibili. |
| Feedback | Attivazione/disattivazione del feedback tattile (consigliata). |
| Sistema | Scorciatoia alle impostazioni Android; gestione del launcher predefinito se pertinente. |
| Ripristino | Ripristino delle sole configurazioni selezionate con protezione contro la perdita involontaria. |

La scelta della mano deve riflettersi in tutto ciò che è legato alla raggiungibilità: origine del Flow, verso radiale, disposizione preferiti, indice alfabetico e accessi inferiori. Cambiarla deve consentire di rifare il wizard; non è sufficiente spostare l'icona da un lato all'altro mantenendo una calibrazione incompatibile.

Il passaggio alle impostazioni di sistema deve aprire le impostazioni reali di Android, non una simulazione web.

Configurazione iniziale proposta: indice alfabetico attivo, tastiera automatica disattivata, feedback tattile attivo se consentito, tema in accordo con la modalità del dispositivo. Lato e calibrazione vengono scelti nel wizard. I preset cromatici della demo (Salvia, Oceano, Alba) sono riferimenti grafici, non vincoli assoluti.

## 11. Design system e accessibilità

### 11.1 Material Design 3

L'interfaccia eredita i principi di Material 3: superfici tonali, gerarchia di colore, contenitori arrotondati, tipografia chiara, stati interattivi ed elevazione dove realmente necessaria. Non si introduce un clone visivamente indistinguibile di un launcher esistente.

- Sfondo e palette coerenti tra Home, Flow, drawer e impostazioni.
- Colori adattati al tema chiaro/scuro, con supporto ai colori dinamici del sistema come scelta consigliata dove compatibile.
- Icone delle app provenienti dal dispositivo, non ridisegnate arbitrariamente.
- Forma/maschera delle icone coerente con l'identità grafica del launcher, preservando la riconoscibilità.
- Contrasto leggibile anche con sfondi complessi.
- Nessuna decorazione che occupi lo spazio utile senza comunicare un'azione o uno stato.
- Titoli e descrizioni essenziali, localizzabili; italiano come lingua di riferimento.

Il prodotto deve rispettare il carattere della demo approvata: look naturale, curve continue, widget morbidi, icone leggibili, Flow organico e un angolo di interazione riconoscibile.

### 11.2 Animazioni e feedback

Le animazioni non devono essere semplici sequenze temporali indipendenti dall'utente. Quelle di apertura/chiusura derivano da un progresso continuo normalizzato (0–1) emesso dal riconoscitore.

- Il dito controlla la progressione della transizione.
- Il movimento inverso inverte la transizione.
- Al rilascio una transizione incompleta termina verso lo stato valido più appropriato.
- Icone e rami compaiono da posizioni coerenti con l'origine o il nodo genitore.
- Le connessioni mantengono curvatura e continuità in ogni fase.
- Il drag and drop anima il riordinamento senza ritardare la risposta al dito.
- Il feedback tattile accompagna cambi di selezione e conferme in modo discreto, evitando vibrazioni continue per ogni campione del dito.

Obiettivo prestazionale: interazione fluida al refresh del dispositivo (almeno 60 fps su hardware di riferimento quando sostenibile); risposta percepibile immediatamente. È un obiettivo di test nativo, non una misurazione prestazionale ottenuta dalla demo.

### 11.3 Accessibilità e alternative

Il sistema deve essere utilizzabile anche senza eseguire gesture perfette:

- tap diretto su elementi e origine Flow;
- lista completa delle app con ricerca;
- Indietro e Home di Android funzionanti;
- nomi e ruoli semantici per controlli, cartelle, app e widget;
- rispetto delle preferenze di testo, contrasto e riduzione delle animazioni;
- modalità sinistra/destra senza percorsi penalizzati;
- aree di interazione sufficienti, anche quando il simbolo è visivamente piccolo.

L'accessibilità non richiede un puntatore volante del Flow. Gli strumenti di assistenza di Android devono poter identificare i controlli reali. Il riconoscimento delle gesture avviene all'interno del launcher, non tramite un servizio di accessibilità usato per intercettare tutto il dispositivo.

## 12. Specifiche per l'app Android reale

### 12.1 Integrazione con il sistema

La versione definitiva deve essere una vera applicazione Home Android, in grado di essere scelta dall'utente come launcher predefinito attraverso i meccanismi del sistema.

Requisiti:

- avvio e ritorno alla Home reali, anche dopo sospensione o terminazione del processo;
- enumerazione delle app avviabili e aggiornamento del catalogo al cambio dei pacchetti;
- recupero delle icone, delle etichette e delle informazioni disponibili tramite il sistema;
- avvio dell'attività corretta dell'app selezionata, con gestione degli errori;
- uso del sistema standard dei widget Android: selezione, associazione autorizzata, eventuale configurazione, rendering, aggiornamento e rilascio delle istanze;
- gestione coerente delle barre e degli inset di sistema, del gesto Indietro e della navigazione Home;
- compatibilità con tastiera, focus, stato del processo e cambi di configurazione;
- scorciatoia verso le impostazioni di sistema;
- gestione dei profili disponibili e delle relative restrizioni, senza duplicare o aggirare le funzioni di sicurezza del sistema.

Il launcher non deve tentare di simulare un sistema operativo dentro una finestra web, mostrare app fittizie, ricostruire la barra di stato o richiedere permessi eccessivi per funzioni non necessarie.

La gestione dei gesti ai bordi è un punto specifico da validare sul dispositivo reale, perché gli spigoli e il bordo inferiore interagiscono con la navigazione di Android. Le aree del Flow devono essere collocate in modo da lasciare al sistema i gesti che gli appartengono, senza compromettere l'uso one-hand.

### 12.2 Dati e persistenza

Modello concettuale, non legato a un database o linguaggio particolare:

```text
AppReference
  id stabile (package/componente e profilo, ove pertinente)

HomeConfiguration
  favorites: lista ordinata (massimo 8) di HomeNode
  homeFolders: registro cartelle Home indipendenti

HomeNode
  AppShortcut(appReference)
  HomeFolder(id, nome, figli ordinati: HomeNode[])

FlowConfiguration
  roots: lista ordinata (massimo 6) di FlowNode

FlowNode
  AppShortcut(appReference)
  FlowBranch(id, nome, figli ordinati: FlowNode[], massimo 6)

WidgetConfiguration
  istanze ospitate, provider, posizione, dimensione

RecentApps
  riferimenti distinti in ordine MRU, massimo 5

GestureProfile
  mano, portata, slide, corsa tangenziale, limiti angolari,
  tolleranze, modello, versione, dimensioni di riferimento

LauncherPreferences
  tema, indice alfabetico, tastiera automatica, feedback,
  stato wizard, versione schema
```

Le scorciatoie sono riferimenti a identità stabili delle attività avviabili; l'etichetta non è una chiave univoca. Un cambiamento del nome o dell'icona di un'app non deve distruggere le scorciatoie.

La configurazione deve sopravvivere a riavvio del processo, riavvio del dispositivo e normali aggiornamenti dell'app. Salvare atomicamente le modifiche a entità e ordine, evitare nodi orfani accidentali, validare capacità e cicli, versionare lo schema e migrare le configurazioni esistenti.

Gli stati transitori (dito premuto, drag ghost, progressi intermedi, app armata) non devono essere ripristinati come azioni attive dopo crash o riavvio. Configurazioni invalide devono essere recuperate in modo sicuro senza generare lanci accidentali.

Le app non più disponibili vengono rimosse dalla lista completa e dalle recenti; eventuali scorciatoie configurate vanno gestite coerentemente, ad esempio nascondendole o rendendole non avviabili e modificabili senza perdere inutilmente la struttura circostante.

### 12.3 Privacy

Il launcher è utilizzabile senza account, cloud o connessione obbligatoria. Preferiti, Flow, ordine, recenti e profilo gesture restano sul dispositivo.

Non sono previsti analytics delle traiettorie, raccolta remota delle app installate, telemetria di utilizzo o accesso globale ai tocchi. Eventuali widget con servizi esterni mantengono i requisiti e le autorizzazioni dei propri provider.

### 12.4 Architettura consigliata

Lo stack nativo non è stato ancora scelto; questa specifica non impone Kotlin, Compose, .NET o un particolare framework UI. Indipendentemente dalla tecnologia, separare:

1. **Android integration:** catalogo e avvio app, widget, lifecycle, Home di sistema, inset.
2. **Domain:** alberi Home/Flow, scorciatoie, recenti, regole di capacità, cartelle e operazioni atomiche.
3. **Gesture engine:** macchina a stati testabile, polarizzazione del movimento, soglie, accumulo, calibrazione, disarmo e annullamento.
4. **Layout engine:** calcolo raggera, archi, curve e hit testing indipendenti dalla portata fisica.
5. **Editor engine:** trascinamento, distinzione merge/reorder, dwell, vincoli e proiezioni di riordinamento.
6. **Presentation:** Home, Flow, drawer, cartelle, wizard, impostazioni, animazioni guidate dal progresso.
7. **Persistence:** configurazioni versionate e dati locali.
8. **Test:** test puri di gesture/alberi, test UI, integrazione Android e prove manuali.

Il rendering non deve essere responsabile di decidere se l'app debba essere avviata. Il motore genera un comando di avvio solo dopo l'evento valido di tap o rilascio. Analogamente, l'editor non deve modificare permanentemente i dati a ogni frame del drag: le posizioni provvisorie sono rappresentate dallo stato della transazione e confermate al drop.

## 13. Flussi utente end-to-end

### 13.1 Prima configurazione

1. L'utente installa Fluid e lo avvia.
2. Viene guidato a selezionarlo come Home Android, secondo il flusso consentito dal sistema.
3. Sceglie la mano dominante.
4. Esegue la calibrazione di apertura, selezione, chiusura e tap, con 1–10 campioni per tipo o rinvia usando il default.
5. Prova il Flow.
6. Trova una Home utilizzabile e un catalogo di app reali. Eventuali preferiti e rami suggeriti vengono costruiti dalle app effettivamente presenti.
7. Personalizza widget, preferiti, cartelle e Flow tramite le impostazioni o le pressioni prolungate.

L'ordine preciso tra wizard e scelta del launcher predefinito può seguire le esigenze Android; il requisito è che l'utente completi i passaggi in modo chiaro, senza schermate bloccanti non recuperabili.

### 13.2 Aprire WhatsApp con una sola mano

1. Slide verso l'esterno dallo spigolo configurato.
2. Rotazione naturale del pollice fino alla selezione di Persone.
3. Slide verso l'esterno: il ramo Persone si apre già a dito premuto.
4. Rotazione per selezionare WhatsApp.
5. Slide verso l'esterno: WhatsApp risulta pronta per l'avvio.
6. Rilascio del dito: si apre WhatsApp.

È possibile staccare il dito tra una fase e l'altra. È possibile sostituire lo slide di conferma con un tap. È possibile annullare l'ultimo slide invertendo il movimento prima del rilascio. Durante il percorso non occorre spostarsi fisicamente sull'icona WhatsApp.

### 13.3 Cambiare ramificazione

L'utente entra in Lavoro → Documenti, ma desidera un'app in Svago. Scorre verso l'interno fino a Lavoro, quindi fino alla radice; ruota il pollice fino a Svago e apre. Non è possibile passare per errore al contenuto di Svago mentre si sta scorrendo tra le app di Documenti.

### 13.4 Creare una cartella Home

L'utente tiene premuta un'icona, trascina Gmail sopra Outlook, mantiene la sovrapposizione finché il target si evidenzia e rilascia. Le due scorciatoie diventano una cartella. Selezionando la cartella in modifica può rinominarla “Posta”, aggiungervi altre app o inserire una sottocartella. Nel Flow non cambia assolutamente nulla.

### 13.5 Configurare il ramo Lavoro

L'utente apre il Flow, tocca le impostazioni, entra nell'editor, aggiunge Teams e Outlook al livello desiderato e li unisce con lo stesso drag and drop. Rinomina il ramo “Lavoro”. Aggiunge Word e Drive, li raggruppa in “Documenti” e annida il nuovo ramo in Lavoro. Tornando alla Home può esplorare il nuovo albero immediatamente.

### 13.6 Cercare una app non presente nei rami

L'utente scorre verso l'alto nella zona centrale della Home. Cerca l'app con la barra in basso oppure scorre l'indice alfabetico. Tocca l'app per avviarla. Alla successiva apertura del Flow, l'app appena utilizzata compare tra le recenti, nei limiti del tracciamento locale.

## 14. Criteri di accettazione MVP

Tutti i criteri seguenti sono requisiti di verifica sul prodotto Android, non risultati di test già eseguiti. Per le prove one-hand, usare il Motorola Edge 50 Neo come riferimento personale del progetto e almeno un ulteriore dispositivo con dimensioni differenti; includere una mano piccola e un display nella classe dei 6,5 pollici.

| ID | Scenario da verificare | Risultato atteso |
|---|---|---|
| H01 | Scorrere orizzontalmente la Home | Non cambia pagina: la Home è unica. |
| H02 | Configurare otto preferiti | Tutti visibili, raggera uniforme, nessuna collisione; non se ne aggiunge un nono. |
| H03 | Aprire una cartella Home con più profondità | Pannello normale, sottocartelle navigabili, Indietro corretto, Flow invariato. |
| H04 | Inserire o rimuovere contenuti Home | Non altera il Flow, non disinstalla app. |
| H05 | Modifica widget da long press | Pannello azioni in basso; aggiunta, trascinamento, ridimensionamento e rimozione funzionano. |
| H06 | Widget senza spazio o drop annullato | Nessuna sovrapposizione; stato precedente conservato. |
| F01 | Aprire/chiudere Flow prima della soglia | Animazione segue il dito e si inverte quando il dito torna indietro. |
| F02 | Raggiungere l'elemento più a destra e più a sinistra | Entrambi raggiungibili senza estensione forzata; zona destra non irraggiungibile. |
| F03 | Scorrere sei elementi dello stesso livello | Movimento angolare fluido, nessuna apertura accidentale di rami durante il normale scorrimento. |
| F04 | Aprire un ramo per tap e per slide | Entrambi funzionano; lo slide apre il ramo prima del rilascio. |
| F05 | Aprire un'app per slide | App armata ma non avviata mentre il dito resta premuto; avvio unico al rilascio valido. |
| F06 | Invertire il dito o annullare prima del rilascio | Il lancio armato viene disattivato; nessun avvio accidentale. |
| F07 | Percorrere almeno tre livelli annidati | Curve sempre lisce, icone non sovrapposte, selezione confinata al livello corrente. |
| F08 | Risalire e passare al ramo accanto | Ritorno al genitore con selezione del ramo precedente, poi scelta di un fratello. |
| F09 | Completare il percorso senza sollevare il dito | Le transizioni si concatenano, nessun avanzamento multiplo involontario, app aperta al rilascio finale. |
| F10 | Spezzare il percorso in gesture distinte | Lo stato rimane stabile tra un gesto e il successivo. |
| F11 | Guardare il Flow in uso | Nessun cursore volante, guida di calibrazione, barra debug o spunta verde. |
| F12 | Provare a inserire il settimo elemento in un livello | Operazione bloccata senza perdita di nodi; rimane possibile raggruppare o rimuovere. |
| C01 | Completare wizard con un campione per tipo | Calibrazione valida e Flow utilizzabile. |
| C02 | Ripetere fino a dieci campioni per tipo | Media aggiornata correttamente; annullamento campione e validazione funzionanti. |
| C03 | Eseguire un movimento sbagliato nel wizard | Feedback e rifiuto del campione; nessuna corruzione del profilo. |
| C04 | Selezionare mano sinistra e calibrare | Origine, archi, preferiti, indice e controlli specchiati; navigazione equivalente. |
| C05 | Calibrare una portata ampia o molto ridotta | Nessun limite artificiale simile a 136 px; tutti gli elementi raggiungibili. |
| C06 | Rinviare/ripetere/annullare la calibrazione | Default utilizzabile; vecchio profilo preservato se annullato; nuovo salvato alla conferma. |
| D01 | Trascinare un'app al centro dell'altra | Target stabile, evidenza merge, creazione cartella al drop. |
| D02 | Sostare nello spazio tra due icone | Riordino dinamico dopo dwell, senza creazione accidentale di cartella. |
| D03 | Annullare dopo più riordini animati | Ripristino dello stato iniziale. |
| D04 | Trascinare app dentro una cartella, o cartella dentro cartella | Inserimento corretto, rispetto dei limiti e prevenzione dei cicli. |
| D05 | Modificare contenuti interni a Home o Flow | Stesso drag & drop; nessuna freccia/handle app o comando crea cartella. |
| D06 | Spostare un nodo al livello superiore | Trasferimento valido oppure rifiuto chiaro se la destinazione è piena. |
| A01 | Aprire drawer con opzione tastiera attiva/disattiva | Rispetto della preferenza. |
| A02 | Cercare app e trascinare sull'indice alfabetico | Risultati reali corretti, sezione aggiornata in tempo reale, niente avvii involontari. |
| A03 | Tirare verso il basso quando la lista è in cima | Pannello segue il dito; inversione e annullamento coerenti. |
| R01 | Aprire più di cinque app, ripetendone una | MRU di cinque app distinte, ordine aggiornato; visibile solo nel Flow. |
| R02 | Toccare recenti e impostazioni | Avvio reale e accesso a impostazioni; separatore e allineamento coerenti. |
| N01 | Impostare Fluid come Home Android e premere Home | Ritorno affidabile al launcher, nessun overlay web. |
| N02 | Avviare app da ogni superficie | L'attività reale corretta viene avviata; ritorno Home pulito. |
| N03 | Installare/disinstallare o disabilitare app | Catalogo e recenti aggiornati, scorciatoie obsolete non avviabili. |
| N04 | Configurare widget reali e interagirvi | Rendering, aggiornamento e interazione secondo disponibilità/permessi del provider. |
| N05 | Riavviare processo e telefono | Widget, preferiti, rami, calibrazione e opzioni persistono; niente drag o app armata residui. |
| N06 | Interagire con tasti/gesture Android e area Flow | Nessuna appropriazione dei gesti di sistema; navigazione coerente nella zona utile. |
| N07 | Cambiare tema, scala testo e dimensioni finestra | Contrasto e layout corretti; interazione ancora raggiungibile. |
| N08 | Verificare fluidità e risposta ai gesti sul dispositivo | Transizioni continue e risposta vicina al refresh senza blocchi percepibili. |

## 15. Perimetro e priorità dello sviluppo

### 15.1 Funzioni incluse (necessarie per dichiarare concluso l'MVP)

- Home Android predefinita e catalogo di app reali.
- Home unica, widget configurabili e 8 preferiti radiali.
- Cartelle Home indipendenti e annidabili.
- Flow radiale con albero modificabile a più livelli e massimo 6 elementi fratelli.
- Riconoscimento adattivo unico, geometria polare, tap/slide, continuità e annullamento.
- Wizard destra/sinistra con 1–10 campioni per tipo e profilo persistente.
- Editor con drag and drop dinamico, area merge 90%, dwell, creazione cartella esclusivamente da due app.
- Drawer con ricerca, indice alfabetico, opzione tastiera e chiusura interattiva.
- Recenti max 5 nel Flow; accesso rapido impostazioni con separatore.
- Impostazioni, stile Material 3, animazioni coerenti, accesso alle impostazioni di sistema.
- Persistenza e gestione degli eventi Android; validazione sul dispositivo reale.

### 15.2 Ordine di implementazione consigliato

| Fase | Obiettivo |
|---|---|
| 1 | Integrazione Android: funzionamento Home, app reali, lifecycle, struttura nativa di base. |
| 2 | Motore Flow e layout radiale riproducendo i comportamenti della demo v30; test delle gesture su telefono. |
| 3 | Wizard e adattamento della portata per entrambe le mani; migliore taratura con prove ergonomiche. |
| 4 | Drawer, ricerca, indice e recenti; navigazione ordinaria completa. |
| 5 | Home con preferiti, alberi Home/Flow, editor comune e drag and drop. |
| 6 | Widget reali, ridimensionamento, gestione e impostazioni. |
| 7 | Material 3 definitivo, accessibilità, persistenza robusta, integrazione gesture di sistema e collaudo dei criteri. |

La prima fase deve verificare subito la compatibilità di gesture e bordi Android, prima di investire nel perfezionamento visuale. Il rischio principale del prodotto è ergonomico, non la realizzazione di un albero dati.

### 15.3 Fuori dal perimetro iniziale

Funzionalità eventualmente future, non necessarie per l'MVP concordato:

- AI per prevedere le app o riorganizzare automaticamente i rami;
- workflow che eseguono automaticamente più azioni o app in sequenza;
- sincronizzazione cloud, account e telemetria;
- cronologia globale delle app utilizzate al di fuori del launcher;
- gestione avanzata di notifiche, badge e shortcut dinamiche delle app;
- marketplace di temi o icon pack e funzioni estese di personalizzazione;
- pagine Home aggiuntive, modalità desktop, layout tablet/foldable dedicati;
- interazione globale del Flow sopra altre app.

La Home unica e l'area unica delle gesture sono scelte di prodotto, non limitazioni provvisorie da eliminare automaticamente in futuro.

## 16. Decisioni aperte e validazione nativa

La specifica separa le **decisioni già consolidate nell'iterazione del prototipo** dalle scelte necessarie per portarle su Android.

Sono consolidate l'esperienza one-hand, l'unica Home, Material 3, Flow gerarchico radiale, lato dominante, calibrazione guidata multimodale, gesture adattive, conferma delle app al rilascio, modifica mediante drag and drop, otto preferiti, cartelle separate e annidabili, recenti limitate a cinque e assenza di debug e spunta verde.

La demo v30 fornisce inoltre riferimenti implementativi quali i sei nodi per livello, il layout a due archi dei preferiti, la geometria polare, le percentuali di aggregazione dei campioni e il dwell di riordinamento. Devono essere mantenuti come baseline, senza trasferire ciecamente i valori CSS dell'interfaccia web.

Le seguenti scelte sono proposte tecniche o di perimetro, da confermare durante lo sviluppo:

| Tema | Orientamento proposto |
|---|---|
| Tecnologia nativa | Non definita; scegliere in funzione di API Android, hosting widget, input e prestazioni. |
| Versioni Android supportate | Definire una matrice min/target e verificarla; nessuna versione minima imposta da questa specifica. |
| Orientamento | Ottimizzare prioritariamente smartphone in verticale; adattarsi in sicurezza alle configurazioni non ottimizzate. |
| Setup iniziale dei contenuti | Suggerire rami e preferiti solo con app installate; consentire personalizzazione completa. |
| Widget | Privilegiare l'hosting dei provider reali, senza richiedere quattro servizi proprietari integrati nella prima release. |
| Recenti | Cronologia locale dei lanci controllati dal launcher, non monitoraggio globale. |
| Aspetto | Palette e modalità adattabili; colori dinamici dove disponibili. |
| Dwell e tolleranze | Partire dai valori della demo, espressi in unità/logica adatte al dispositivo; rifinire con prove ergonomiche. |
| Rimozioni/reset | Proteggere le configurazioni tramite conferma o undo. |
| Profili e restrizioni Android | Gestione secondo gli accessi legittimamente esposti dal sistema; verificare il supporto effettivo. |

Le integrazioni con il ruolo Home, il sistema dei widget, l'avvio delle attività, i profili, gli inset, le gesture riservate al sistema e i requisiti delle versioni Android devono essere validate nell'app reale. I requisiti funzionali non implicano che la demo web li implementi o che siano già stati collaudati.

---

**Definizione di completamento:** FlowLauncher è pronto come MVP quando può sostituire il launcher abituale su un telefono Android, consentendo a una persona di configurare la propria mano, organizzare i propri contenuti, raggiungere qualunque app del Flow a più livelli con una sola mano e aprirla intenzionalmente senza perdere la familiarità della Home, dei widget e della lista completa di Android. Tutti i criteri applicabili della sezione 14 devono essere verificati sul dispositivo reale.
