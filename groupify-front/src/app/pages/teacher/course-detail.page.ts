import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, computed, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { CourseGroupApi } from '../../core/api/course-group-api.service';
import { MockDb } from '../../core/mock/mock-db';
import { Course, Project } from '../../core/models';
import { ToastService } from '../../core/toast.service';

@Component({
  selector: 'app-course-detail',
  imports: [FormsModule, RouterLink, DatePipe, DecimalPipe],
  template: `
    @if (course(); as c) {
      <div class="page">
        <div class="page-title">
          <div>
            <a routerLink="/app/courses" class="small muted"><span class="mi" style="font-size:16px">arrow_back</span> Modules</a>
            <h1>{{ c.code }} · {{ c.title }}</h1>
            <p>{{ c.className }} · {{ c.enrolledIds.length }} étudiants inscrits</p>
          </div>
          <div class="tabs">
            <button [class.active]="tab() === 'projects'" (click)="tab.set('projects')">Projets</button>
            <button [class.active]="tab() === 'students'" (click)="tab.set('students')">Inscriptions</button>
          </div>
        </div>

        @if (tab() === 'projects') {
          <div class="grid g-2">
            @for (p of projects(); track p.id) {
              <div class="card lift">
                <div class="row between"><h2>{{ p.title }}</h2><span class="chip">{{ p.groupSize }} / groupe</span></div>
                <p class="muted mt-s">{{ p.description }}</p>
                <div class="row wrap mt-s small"><span>📅 Échéance {{ p.deadline | date:'dd/MM/yyyy' }}</span><span>📦 {{ deliverablesOf(p.id) }} livrables</span></div>
                <div class="dashed-h"></div>
                <div class="row between">
                  @if (publishedOf(p.id); as n) {
                    <span class="chip green">✅ {{ n }} groupes publiés</span>
                  } @else {
                    <span class="chip yellow">Groupes non constitués</span>
                  }
                  <a class="btn primary sm" [routerLink]="['/app/grouping', p.id]"><span class="mi">auto_awesome</span> {{ publishedOf(p.id) ? 'Voir les groupes' : 'Constituer les groupes' }}</a>
                </div>
              </div>
            }
            <div class="card yellow">
              <h3>Nouveau projet</h3>
              <div class="col mt-s">
                <input class="input" [(ngModel)]="np.title" placeholder="Titre du projet" />
                <textarea class="input" [(ngModel)]="np.description" placeholder="Description"></textarea>
                <div class="row">
                  <div class="field" style="width:140px"><label>Taille</label><input class="input" type="number" min="2" max="8" [(ngModel)]="np.groupSize" /></div>
                  <div class="field grow"><label>Échéance</label><input class="input" type="date" [(ngModel)]="np.deadline" /></div>
                </div>
                <button class="btn primary" [disabled]="!np.title" (click)="createProject(c)">Créer le projet</button>
              </div>
            </div>
          </div>
        } @else {
          <div class="card">
            <div class="card-head">
              <h3><span class="mi">group_add</span> Inscrire des étudiants</h3>
              <div class="row">
                <select class="input" style="width:260px" [(ngModel)]="toEnroll">
                  <option [ngValue]="null">Choisir un étudiant…</option>
                  @for (s of notEnrolled(); track s.id) { <option [ngValue]="s.id">{{ s.firstName }} {{ s.lastName }}</option> }
                </select>
                <button class="btn primary" [disabled]="!toEnroll" (click)="enroll(c)">Inscrire</button>
              </div>
            </div>
            <div class="table-wrap">
              <table class="tbl">
                <thead><tr><th>Étudiant</th><th>Profil</th><th>GPA</th><th>Groupe</th></tr></thead>
                <tbody>
                  @for (id of c.enrolledIds; track id) {
                    <tr>
                      <td><b>{{ nameOf(id) }}</b> <span class="small muted">{{ id }}</span></td>
                      <td>
                        @if (profileOf(id)?.status === 'COMPLETE') { <span class="chip green">Complet</span> }
                        @else { <span class="chip pink">{{ profileOf(id)?.completionRate ?? 0 }} %</span> }
                      </td>
                      <td>{{ profileOf(id)?.gpa | number:'1.1-1' }}</td>
                      <td>{{ groupOf(id) ?? '—' }}</td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
          </div>
        }
      </div>
    }
  `,
})
export class CourseDetailPage {
  id = input.required<string>();
  private api = inject(CourseGroupApi);
  private toast = inject(ToastService);
  private db = inject(MockDb);
  course = signal<Course | null>(null);
  projects = signal<Project[]>([]);
  tab = signal<'projects' | 'students'>('projects');
  toEnroll: string | null = null;
  np = { title: '', description: '', groupSize: 4, deadline: '' };
  notEnrolled = computed(() => this.db.users.filter((u) => u.role === 'STUDENT' && !this.course()?.enrolledIds.includes(u.id)));

  ngOnInit() { this.load(); }
  load() {
    const id = Number(this.id());
    this.api.course(id).subscribe({ next: (c) => this.course.set({ ...c }), error: (e) => this.toast.fromError(e) });
    this.api.projects(id).subscribe((p) => this.projects.set(p));
  }
  nameOf(id: string) { return this.db.name(id); }
  profileOf(id: string) { return this.db.profile(id); }
  groupOf(id: string) { return this.db.groups.find((g) => g.status === 'PUBLISHED' && g.memberIds.includes(id) && this.projects().some((p) => p.id === g.projectId))?.name; }
  deliverablesOf(id: number) { return this.db.deliverables.filter((d) => d.projectId === id).length; }
  publishedOf(id: number) { return this.db.groups.filter((g) => g.projectId === id && g.status === 'PUBLISHED').length; }

  enroll(c: Course) {
    if (!this.toEnroll) return;
    this.api.enroll(c.id, [this.toEnroll]).subscribe({
      next: () => { this.toast.success('Étudiant inscrit'); this.toEnroll = null; this.load(); },
      error: (e) => this.toast.fromError(e),
    });
  }

  createProject(c: Course) {
    const deadline = this.np.deadline ? new Date(this.np.deadline).toISOString() : new Date(Date.now() + 30 * 864e5).toISOString();
    this.api.createProject({ courseId: c.id, title: this.np.title, description: this.np.description, groupSize: +this.np.groupSize, deadline }).subscribe({
      next: () => { this.toast.success('Projet créé'); this.np = { title: '', description: '', groupSize: 4, deadline: '' }; this.load(); },
      error: (e) => this.toast.fromError(e),
    });
  }
}
