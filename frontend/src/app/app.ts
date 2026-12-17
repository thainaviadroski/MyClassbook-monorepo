import { Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { Breadcrumbs } from './components/breadcrumbs/breadcrumbs';
import { Footer } from './layout/footer/footer';
import { Navbar } from './layout/navbar/navbar';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, Navbar, Footer, Breadcrumbs],
  templateUrl: './app.html',
  styleUrl: './app.css'
})
export class App {}
