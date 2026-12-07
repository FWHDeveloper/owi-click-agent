import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

export interface ChatResponse {
  reply: string;
}

export interface UploadResponse {
  message: string;
}

@Injectable({
  providedIn: 'root'
})
export class AgentService {
  private http = inject(HttpClient);
  private readonly apiUrl = 'http://localhost:8080/api';
  private readonly sessionId = 'owi-' + Math.floor(Math.random() * 100000);

  sendMessage(question: string, model: string): Observable<ChatResponse> {
    return this.http.post<ChatResponse>(`${this.apiUrl}/chat`, {
      session: this.sessionId,
      question,
      model
    });
  }
  uploadPdf(file: File): Observable<UploadResponse> {
    const formData = new FormData();
    formData.append('file', file);
    return this.http.post<UploadResponse>(`${this.apiUrl}/upload-pdf`, formData);
  }
  getModels(): Observable<string[]> {
  return this.http.get<string[]>(`${this.apiUrl}/models`);
}

}
