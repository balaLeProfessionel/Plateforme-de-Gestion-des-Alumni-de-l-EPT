import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { EvenementPublic, TemoignagePublic } from '../../../core/services/models/vitrine.model';
import { PHOTOS_PROMOTIONS } from '../contenu-vitrine';
import { PageVitrine } from './page-vitrine';

describe('PageVitrine', () => {
  let fixture: ComponentFixture<PageVitrine>;
  let page: HTMLElement;
  let http: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [PageVitrine],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    fixture = TestBed.createComponent(PageVitrine);
    await fixture.whenStable();
    page = fixture.nativeElement as HTMLElement;
    http = TestBed.inject(HttpTestingController);
  });

  async function repondre(evenements: EvenementPublic[], temoignages: TemoignagePublic[]): Promise<void> {
    http.expectOne('/api/public/evenements').flush(evenements);
    http.expectOne('/api/public/temoignages').flush(temoignages);
    await fixture.whenStable();
  }

  it('a un seul titre de premier niveau', () => {
    const titres = page.querySelectorAll('h1');
    expect(titres.length).toBe(1);
    expect(titres[0].textContent).toContain('Les diplômés de Polytechnique Thiès se retrouvent ici.');
  });

  it('suit l ordre voulu de la page', async () => {
    await repondre(
      [{ titre: 'Forum', lieu: 'Campus', dateDebut: '2030-01-15T09:00:00Z', urlImage: null }],
      [{ nom: 'Awa Sow', promotion: 'D2018', fonction: 'Ingénieure', organisation: 'Kër Data', pays: 'Sénégal', texte: 'Un propos.', urlPhoto: null }]
    );

    const titres = Array.from(page.querySelectorAll('h1, main h2')).map((titre) => titre.textContent?.trim());
    expect(titres).toEqual([
      'Les diplômés de Polytechnique Thiès se retrouvent ici.',
      'Le campus reste le vôtre.',
      'Un seul endroit pour le réseau de l’école.',
      'Par où commencer ?',
      'Plus de cinquante ans de promotions.',
      'Prochains rendez-vous.',
      'Témoignages',
      'Rejoignez l’annuaire de votre école.'
    ]);
    expect(page.querySelector('#actualites li')?.textContent).toContain('Forum');
    expect(page.querySelector('#temoignages figcaption')?.textContent).toContain('Awa Sow (D2018)');
  });

  it('garde les ancres des autres pages et de la recherche sur le site', () => {
    for (const ancre of ['ecole', 'plateforme', 'profils', 'promotions', 'actualites', 'rejoindre']) {
      expect(page.querySelector(`#${ancre}`), ancre).not.toBeNull();
    }
  });

  it('ne garde pas de section vide ni en erreur', async () => {
    http.expectOne('/api/public/evenements').flush([]);
    http.expectOne('/api/public/temoignages').flush({}, { status: 500, statusText: 'Erreur' });
    await fixture.whenStable();

    expect(page.querySelector('#actualites')).toBeNull();
    expect(page.querySelector('#temoignages')).toBeNull();
  });

  describe('en-tête', () => {
    it('mène aux rubriques, à la recherche, à la connexion et à l inscription', () => {
      const liens = Array.from(page.querySelectorAll<HTMLAnchorElement>('.rubriques a'));
      expect(liens.map((lien) => lien.getAttribute('href'))).toEqual([
        '/annuaire-diplomes', '/mentorat', '/#actualites', '/stages', '/#ecole', '/connexion', '/inscription'
      ]);
      const barre = page.querySelector<HTMLElement>('.barre');
      expect(barre?.querySelector('a[href="/recherche"]')?.getAttribute('aria-label')).toBe('Rechercher sur le site');
      expect(barre?.querySelector('.bouton-connexion')?.getAttribute('href')).toBe('/connexion');
      expect(barre?.querySelector('.bouton-inscription')?.getAttribute('href')).toBe('/inscription');
    });

    it('annonce ce qui demande une connexion et ce qui n est pas encore disponible', () => {
      expect(page.querySelector('.rubriques a[href="/mentorat"]')?.textContent).toContain('(après connexion)');
      expect(page.querySelector('.rubriques a[href="/stages"]')?.textContent).toContain('(à venir)');
    });

    it('ouvre le menu, le referme avec Echap et rend le focus au bouton', async () => {
      const bouton = page.querySelector<HTMLButtonElement>('.bouton-menu');
      const rubriques = page.querySelector<HTMLElement>('.rubriques');
      expect(bouton?.getAttribute('aria-expanded')).toBe('false');
      expect(bouton?.getAttribute('aria-controls')).toBe(rubriques?.id);

      bouton?.click();
      await fixture.whenStable();
      expect(bouton?.getAttribute('aria-expanded')).toBe('true');
      expect(rubriques?.classList.contains('ouvert')).toBe(true);

      bouton?.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true }));
      await fixture.whenStable();
      expect(bouton?.getAttribute('aria-expanded')).toBe('false');
      expect(rubriques?.classList.contains('ouvert')).toBe(false);
      expect(document.activeElement === bouton || !document.contains(bouton)).toBe(true);
    });

    it('place le bouton Menu juste avant les liens qu il ouvre, pour la tabulation', () => {
      const bouton = page.querySelector('.bouton-menu');
      expect(bouton?.nextElementSibling?.id).toBe('rubriques-entete');
    });

    it('referme le menu au clic en dehors', async () => {
      const bouton = page.querySelector<HTMLButtonElement>('.bouton-menu');
      bouton?.click();
      await fixture.whenStable();

      document.body.click();
      await fixture.whenStable();
      expect(bouton?.getAttribute('aria-expanded')).toBe('false');
    });
  });

  describe('bannière', () => {
    it('mène à l annuaire et à l inscription', () => {
      const liens = Array.from(page.querySelectorAll<HTMLAnchorElement>('.banniere .actions a'));
      expect(liens.map((lien) => [lien.textContent?.trim(), lien.getAttribute('href')])).toEqual([
        ['Rechercher un diplômé', '/annuaire-diplomes'],
        ['Créer mon compte', '/inscription']
      ]);
      expect(page.querySelector('.banniere form')).toBeNull();
    });

    it('marque le nombre de diplômés comme provisoire', () => {
      expect(page.querySelector('.pastille small')?.textContent).toContain('chiffre provisoire');
    });
  });

  describe('volets de la plateforme', () => {
    const boutons = () => Array.from(page.querySelectorAll<HTMLButtonElement>('#plateforme h3 button'));

    it('ouvre un seul volet à la fois', async () => {
      expect(boutons().map((bouton) => bouton.getAttribute('aria-expanded'))).toEqual(['true', 'false', 'false', 'false']);

      boutons()[2].click();
      await fixture.whenStable();
      expect(boutons().map((bouton) => bouton.getAttribute('aria-expanded'))).toEqual(['false', 'false', 'true', 'false']);
      expect(page.querySelector('#plateforme li.ouvert h3')?.textContent).toContain('Événements');
    });

    it('laisse chaque lien atteignable au clavier et ouvre son volet quand il reçoit le focus', async () => {
      expect(page.querySelectorAll('#plateforme [inert]').length).toBe(0);
      page.querySelector<HTMLAnchorElement>('#plateforme .detail a[href="/mentorat"]')?.focus();
      await fixture.whenStable();
      expect(boutons()[1].getAttribute('aria-expanded')).toBe('true');
    });

    it('mène chaque volet à sa page et signale ce qui n est pas disponible', () => {
      const liens = Array.from(page.querySelectorAll<HTMLAnchorElement>('#plateforme .detail a'));
      expect(liens.map((lien) => lien.getAttribute('href'))).toEqual(['/annuaire-diplomes', '/mentorat', '/#actualites', '/stages']);
      expect(liens[1].textContent).toContain('(après connexion)');
      expect(page.querySelectorAll('#plateforme .bientot').length).toBe(1);
    });
  });

  it('propose une entrée par profil', () => {
    const liens = Array.from(page.querySelectorAll<HTMLAnchorElement>('#profils a'));
    expect(liens.map((lien) => lien.getAttribute('href'))).toEqual(['/inscription', '/connexion', '/inscription']);
  });

  describe('promotions', () => {
    it('affiche une photo par promotion et fait défiler la pellicule avec les flèches, sauf aux bornes', async () => {
      const pellicule = page.querySelector<HTMLElement>('#pellicule-promotions');
      expect(pellicule?.querySelectorAll('li').length).toBe(PHOTOS_PROMOTIONS.length);
      if (!pellicule) return;

      const scrollBy = vi.fn();
      pellicule.scrollBy = scrollBy;
      Object.defineProperty(pellicule, 'scrollWidth', { value: 3000 });
      Object.defineProperty(pellicule, 'clientWidth', { value: 1000 });
      const precedent = page.querySelector<HTMLButtonElement>('[aria-label="Photos précédentes"]');
      const suivant = page.querySelector<HTMLButtonElement>('[aria-label="Photos suivantes"]');

      const defilerA = async (position: number) => {
        pellicule.scrollLeft = position;
        pellicule.dispatchEvent(new Event('scroll'));
        await fixture.whenStable();
      };

      await defilerA(0);
      expect(precedent?.getAttribute('aria-disabled')).toBe('true');
      precedent?.click();
      suivant?.click();

      await defilerA(1000);
      expect(precedent?.getAttribute('aria-disabled')).toBe('false');
      precedent?.click();

      await defilerA(2000);
      expect(suivant?.getAttribute('aria-disabled')).toBe('true');
      suivant?.click();
      expect(scrollBy.mock.calls.map(([options]) => (options as ScrollToOptions).left)).toEqual([440, -440]);
    });

    it('écrit l année de création sans séparateur et signale les chiffres provisoires', () => {
      const valeurs = Array.from(page.querySelectorAll('.chiffres dd')).map((dd) => dd.textContent?.trim());
      expect(valeurs).toContain('1973');
      expect(page.querySelector('.chiffres .note')?.textContent).toContain('provisoires');
    });
  });

  it('rappelle la règle de vérification des comptes', () => {
    expect(page.querySelector('#rejoindre .note-verification')?.textContent).toContain('@ept.edu.sn');
  });

  it('signale le lien externe qui s ouvre dans un nouvel onglet', () => {
    const externe = page.querySelector<HTMLAnchorElement>('a[href="https://ept.edu.sn"]');
    expect(externe?.getAttribute('rel')).toBe('noopener noreferrer');
    expect(externe?.textContent).toContain('(nouvel onglet)');
  });

  it('nomme chaque icône de l école dans le pied de page', () => {
    const liens = Array.from(page.querySelectorAll<HTMLAnchorElement>('app-pied-vitrine app-liens-ecole a'));
    expect(liens.map((lien) => lien.getAttribute('aria-label'))).toEqual([
      'LinkedIn de l’EPT (nouvel onglet)',
      'Facebook de l’EPT (nouvel onglet)',
      'YouTube de l’EPT (nouvel onglet)',
      'Écrire à l’EPT (contact@ept.sn)'
    ]);
    expect(liens[3].getAttribute('href')).toBe('mailto:contact@ept.sn');
    expect(liens[3].hasAttribute('target')).toBe(false);
  });

  it('liste les rubriques à venir dans le pied de page', () => {
    const bientot = Array.from(page.querySelectorAll<HTMLAnchorElement>('app-pied-vitrine nav[aria-label="Bientôt"] a'));
    expect(bientot.map((lien) => lien.getAttribute('href'))).toEqual(['/stages', '/mobilites', '/conventions', '/partenariats', '/offres-emploi']);
    expect(bientot.every((lien) => lien.textContent?.includes('(à venir)'))).toBe(true);
  });
});
