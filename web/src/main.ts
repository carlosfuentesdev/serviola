import {bootstrapApplication} from '@angular/platform-browser';
import {Raiz} from './app/raiz';

bootstrapApplication(Raiz).catch((error: unknown) => console.error(error));
