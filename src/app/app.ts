import { Component, signal } from '@angular/core';
import { ChatComponent } from './components/chat/chat';

@Component({
  imports: [ChatComponent],
  selector: 'app-root',
  styleUrl: './app.css',
  templateUrl: './app.html',
})
export class App {
  protected readonly title = signal('owi-click-ui');
}
