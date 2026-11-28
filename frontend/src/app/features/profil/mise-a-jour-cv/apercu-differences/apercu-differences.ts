import { Component, computed, input, linkedSignal, output } from '@angular/core';
import { ChangementCv, DifferencesCv } from '../../../../core/services/models/import-cv.model';
import {
  libelleChampIdentite,
  libelleChampParcours,
  libelleLangue,
  periodeLisible,
  valeurIdentite,
  valeurParcours
} from '../affichage-differences';

/** Une ligne de l'aperçu, quelle que soit la rubrique. */
interface Proposition {
  cle: string;
  id: string;
  nouveau: boolean;
  titre: string;
  detail: string | null;
  changements: { champ: string; actuel: string; propose: string }[];
}

interface Rubrique {
  id: string;
  titre: string;
  propositions: Proposition[];
}

/**
 * Aperçu de ce que le nouveau CV apporte, à accepter ou écarter une ligne à la fois. Rien n'est écrit tant
 * que le membre n'a pas validé. Les ajouts sont cochés d'avance ; ce qui remplacerait une information déjà
 * saisie ne l'est jamais.
 */
@Component({
  selector: 'app-apercu-differences',
  templateUrl: './apercu-differences.html',
  styleUrl: './apercu-differences.scss'
})
export class ApercuDifferences {
  readonly differences = input.required<DifferencesCv>();
  readonly enregistrement = input(false);
  readonly erreur = input<string | null>(null);
  readonly valider = output<string[]>();
  readonly annuler = output<void>();

  protected readonly rubriques = computed((): Rubrique[] => {
    const d = this.differences();
    const rubriques: Rubrique[] = [
      {
        id: 'identite', titre: 'Informations personnelles',
        propositions: d.identite.map((c) => ({
          cle: c.cle, id: identifiant(c.cle), nouveau: c.actuel === null,
          titre: libelleChampIdentite(c.champ),
          detail: c.actuel === null ? valeurIdentite(c.champ, c.propose) : null,
          changements: c.actuel === null ? [] : [{ champ: libelleChampIdentite(c.champ),
            actuel: valeurIdentite(c.champ, c.actuel), propose: valeurIdentite(c.champ, c.propose) }]
        }))
      },
      {
        id: 'formations', titre: 'Formations',
        propositions: d.formations.map((f) => ({
          cle: f.cle, id: identifiant(f.cle), nouveau: f.nature === 'NOUVEAU',
          titre: actuel(f.changements, 'libelle') ?? f.propose.libelle,
          detail: f.nature === 'NOUVEAU'
            ? [f.propose.etablissement, periodeLisible(f.propose.dateDebut, f.propose.dateFin, f.propose.enCours)].filter(Boolean).join(' · ')
            : f.organismeActuel,
          changements: lignes(f.changements)
        }))
      },
      {
        id: 'experiences', titre: 'Expériences',
        propositions: d.experiences.map((e) => ({
          cle: e.cle, id: identifiant(e.cle), nouveau: e.nature === 'NOUVEAU',
          titre: actuel(e.changements, 'poste') ?? e.propose.poste,
          detail: e.nature === 'NOUVEAU'
            ? [e.propose.organisme, periodeLisible(e.propose.dateDebut, e.propose.dateFin, e.propose.enCours)].filter(Boolean).join(' · ')
            : e.organismeActuel,
          changements: lignes(e.changements)
        }))
      },
      {
        id: 'competences', titre: 'Compétences',
        propositions: d.competences.map((c) => ({
          cle: c.cle, id: identifiant(c.cle), nouveau: true, titre: c.libelle, detail: null, changements: []
        }))
      },
      {
        id: 'langues', titre: 'Langues',
        propositions: d.langues.map((l) => ({
          cle: l.cle, id: identifiant(l.cle), nouveau: l.nature === 'NOUVEAU', titre: libelleLangue(l), detail: null,
          changements: []
        }))
      }
    ];
    return rubriques.filter((r) => r.propositions.length > 0);
  });

  protected readonly toutes = computed(() => this.rubriques().flatMap((r) => r.propositions));

  /** Ajouts cochés d'avance ; un remplacement attend l'accord explicite du membre. */
  protected readonly acceptees = linkedSignal(
    () => new Set(this.toutes().filter((p) => p.nouveau).map((p) => p.cle)));

  protected readonly nombre = computed(() => this.acceptees().size);

  protected basculer(cle: string, coche: boolean): void {
    this.acceptees.update((actuelles) => {
      const suivantes = new Set(actuelles);
      if (coche) suivantes.add(cle);
      else suivantes.delete(cle);
      return suivantes;
    });
  }

  protected toutCocher(coche: boolean): void {
    this.acceptees.set(coche ? new Set(this.toutes().map((p) => p.cle)) : new Set());
  }

  protected envoyer(): void {
    if (this.nombre() === 0 || this.enregistrement()) return;
    this.valider.emit([...this.acceptees()]);
  }

  protected surChangement(cle: string, evenement: Event): void {
    this.basculer(cle, (evenement.target as HTMLInputElement).checked);
  }
}

function identifiant(cle: string): string {
  return 'proposition-' + cle.replace(/[^a-zA-Z0-9-]/g, '-');
}

/** Intitulé actuel d'un élément renommé par le CV : c'est sous ce nom que le membre le connaît. */
function actuel(changements: ChangementCv[], champ: ChangementCv['champ']): string | null {
  return changements.find((c) => c.champ === champ)?.actuel ?? null;
}

function lignes(changements: ChangementCv[]): Proposition['changements'] {
  return changements.map((c) => ({
    champ: libelleChampParcours(c.champ),
    actuel: valeurParcours(c.champ, c.actuel),
    propose: valeurParcours(c.champ, c.propose)
  }));
}
