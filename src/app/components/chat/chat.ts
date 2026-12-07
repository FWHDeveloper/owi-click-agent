import { Component, OnInit, signal, computed, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { HttpClient } from '@angular/common/http';

export type Lang = 'en' | 'fr';

interface ChatMessage {
  sender: 'user' | 'bot';
  text: string;
  meta?: string;
}

const TRANSLATIONS: Record<Lang, {
  titlePrefix: string;
  titleHighlight: string;
  badge: string;
  modelLabel: string;
  uploadBtn: string;
  uploading: string;
  placeholder: string;
  sendBtn: string;
  typing: string;
  welcome: string;
  quickActions: { label: string; prompt: string }[];
}> = {
  en: {
    titlePrefix: 'Orange Wholesale',
    titleHighlight: 'Sovereign AI Agent',
    badge: '100% On-Premise • Click & New BSS',
    modelLabel: 'Model:',
    uploadBtn: '📄 Upload SLA PDF',
    uploading: 'Indexing PDF...',
    placeholder: 'Ask about Click tariffs, Hannibal cable tickets, or SLA clauses...',
    sendBtn: 'Send',
    typing: 'Agent is querying Click APIs & local RAG...',
    welcome: 'Hello! I am your sovereign Orange Wholesale assistant. Ask me for a Click quote (TMF620), check cable trouble tickets (TMF621), or upload an SLA PDF.',
    quickActions: [
      { label: '💶 Quote Bizerte ↔ Marseille', prompt: 'What is the Click tariff between Bizerte and Marseille?' },
      { label: '🛠️ Hannibal Cable Tickets', prompt: 'Are there any trouble tickets on the Hannibal cable?' },
      { label: '📜 Check SLA Penalties', prompt: 'Summarize the SLA penalty clauses and restoration guarantees in the uploaded PDF.' },
      { label: '⚡ Order 10 Gbps Link', prompt: 'Order a 10,000 Mbps link between Bizerte and Marseille.' }
    ]
  },
  fr: {
    titlePrefix: 'Orange Wholesale',
    titleHighlight: 'Agent IA Souverain',
    badge: '100% On-Premise • Click & New BSS',
    modelLabel: 'Modèle :',
    uploadBtn: '📄 Charger PDF SLA',
    uploading: 'Indexation PDF...',
    placeholder: 'Demandez un tarif Click, un ticket câble Hannibal ou une clause SLA...',
    sendBtn: 'Envoyer',
    typing: 'L’agent interroge les APIs Click et le RAG local...',
    welcome: 'Bonjour ! Je suis votre assistant souverain Orange Wholesale. Demandez un tarif Click (TMF620), vérifiez les tickets incidents (TMF621) ou chargez un contrat PDF.',
    quickActions: [
      { label: '💶 Tarif Bizerte ↔ Marseille', prompt: 'Quel est le tarif Click entre Bizerte et Marseille ?' },
      { label: '🛠️ Tickets Câble Hannibal', prompt: 'Y a-t-il des tickets de panne sur le câble Hannibal ?' },
      { label: '📜 Clauses Pénalités SLA', prompt: 'Résume les clauses de pénalités SLA et garanties de rétablissement dans le PDF.' },
      { label: '⚡ Commander Lien 10 Gbps', prompt: 'Commande une liaison de 10 000 Mbps entre Bizerte et Marseille.' }
    ]
  }
};

@Component({
  selector: 'app-chat',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './chat.html',
  styleUrls: ['./chat.css']
})
export class ChatComponent implements OnInit {
  private http = inject(HttpClient);
  private readonly apiUrl: string =
  (typeof window !== 'undefined' && (window as any).__env?.apiUrl) ||
  'http://localhost:8080/api';

  lang = signal<Lang>('en');
  t = computed(() => TRANSLATIONS[this.lang()]);

  models = signal<string[]>(['qwen3.5:4b', 'qwen3.8:27b']);
  selectedModel = signal<string>('qwen3.5:4b');
  userInput = signal<string>('');
  isLoading = signal<boolean>(false);
  isUploading = signal<boolean>(false);
  messages = signal<ChatMessage[]>([]);

  ngOnInit(): void {
    this.messages.set([{ sender: 'bot', text: this.t().welcome }]);
    this.http.get<string[]>(`${this.apiUrl}/models`).subscribe({
      next: (list) => { if (list?.length) this.models.set(list); },
      error: () => console.warn('Using fallback Ollama model list')
    });
  }

  switchLanguage(newLang: Lang): void {
    if (this.lang() === newLang) return;
    this.lang.set(newLang);
    // Replace initial greeting if conversation hasn't started yet
    if (this.messages().length === 1 && this.messages()[0].sender === 'bot') {
      this.messages.set([{ sender: 'bot', text: this.t().welcome }]);
    }
  }

  useQuickAction(prompt: string): void {
    this.userInput.set(prompt);
    this.sendMessage();
  }

  sendMessage(): void {
    const text = this.userInput().trim();
    if (!text || this.isLoading()) return;

    this.messages.update(m => [...m, { sender: 'user', text }]);
    this.userInput.set('');
    this.isLoading.set(true);
    const startTime = performance.now();

    this.http.post<{ reply: string }>(`${this.apiUrl}/chat`, {
      session: 'owi-session-1',
      question: text,
      model: this.selectedModel(),
      lang: this.lang()
    }).subscribe({
      next: (res) => {
        const elapsed = ((performance.now() - startTime) / 1000).toFixed(2);
        this.messages.update(m => [
          ...m,
          { sender: 'bot', text: res.reply, meta: `${this.selectedModel()} • ${elapsed}s` }
        ]);
        this.isLoading.set(false);
      },
      error: () => {
        const errMsg = this.lang() === 'fr'
          ? 'Erreur de connexion avec le backend Spring AI.'
          : 'Connection error with Spring AI backend.';
        this.messages.update(m => [...m, { sender: 'bot', text: errMsg }]);
        this.isLoading.set(false);
      }
    });
  }

  onFileSelected(event: Event): void {
    const input = event.target as HTMLInputElement;
    if (!input.files?.length) return;

    const file = input.files[0];
    const formData = new FormData();
    formData.append('file', file);
    formData.append('lang', this.lang());

    this.isUploading.set(true);
    this.http.post<{ message: string }>(`${this.apiUrl}/upload-pdf`, formData).subscribe({
      next: (res) => {
        this.messages.update(m => [...m, { sender: 'bot', text: `📄 ${res.message}` }]);
        this.isUploading.set(false);
        input.value = '';
      },
      error: () => {
        this.isUploading.set(false);
        input.value = '';
      }
    });
  }
}
