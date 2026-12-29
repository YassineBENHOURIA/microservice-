import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { CourseGroupApi } from '../../core/api/course-group-api.service';
import { MockDb } from '../../core/mock/mock-db';
import { Course } from '../../core/models';
import { ToastService } from '../../core/toast.service';

@Component({
  selector: 'app-courses',
  imports: [FormsModule, RouterLink],
  template: `
    <div class="page">
      <div class="page-title">
        <div><h1>Modules et projets</h1><p>Course / Group Service · GET /api/courses</p></div>
        <button class="btn primary" (click)="showForm.set(!showForm())"><span class="mi">add</span> Nouveau module</button>
      </div>

      @if (showForm()) {
        <div class="card yellow pop">
          <div class="row wrap">
            <div class="field" style="width:140px"><label>Code</label><input class="input" [(ngModel)]="form.code" placeholder="AWD" /></div>
            <div class="field grow"><label>Intitulé</label><input class="input" [(ngModel)]="form.title" placeholder="Applications Web Distribuées" /></div>
            <div class="field" style="width:160px"><label>Classe</label><input class="input" [(ngModel)]="form.className" placeholder="4DAS1" /></div>
            <button class="btn primary" style="align-self:flex-end" (click)="create()">Créer</button>
          </div>
        </div>
      }

      <div class="grid g-3">
        @for (c of courses(); track c.id; let i = $index) {
          <a class="card lift course" [routerLink]="['/app/courses', c.id]" [class]="'card lift course ' + colors[i % colors.length]">
            <div class="row between"><span class="chip dark">{{ c.code }}</span><span class="chip">{{ c.className }}</span></div>
            <h2 class="mt-s">{{ c.title }}</h2>
            <div class="row wrap mt-s small">
              <span>🎓 {{ c.enrolledIds.length }} étudiants</span>
              <span>📁 {{ projectsOf(c.id) }} projet(s)</span>
              <span>👥 {{ groupsOf(c.id) }} groupes</span>
            </div>
            <span class="btn sm mt" style="align-self:flex-start">Ouvrir <span class="mi">arrow_forward</span></span>
          </a>
        } @empty { <div class="card empty">Aucun module.</div> }
      </div>
    </div>
  `,
  styles: [`.course{display:flex;flex-direction:column;min-height:190px}.course:hover{transform:translateY(-2px)}`],
})
export class CoursesPage {
  private api = inject(CourseGroupApi);
  private toast = inject(ToastService);
  private db = inject(MockDb);
  courses = signal<Course[]>([]);
  showForm = signal(false);
  form = { code: '', title: '', className: '' };
  colors = ['yellow', 'blue', 'green', 'pink', 'purple', 'orange'];

  constructor() { this.load(); }
  load() { this.api.courses().subscribe((c) => this.courses.set(c)); }
  projectsOf(id: number) { return this.db.projects.filter((p) => p.courseId === id).length; }
  groupsOf(id: number) { return this.db.groups.filter((g) => this.db.projects.find((p) => p.id === g.projectId)?.courseId === id && g.status === 'PUBLISHED').length; }

  create() {
    this.api.createCourse({ ...this.form }).subscribe({
      next: () => { this.toast.success('Module créé (201)'); this.showForm.set(false); this.form = { code: '', title: '', className: '' }; this.load(); },
      error: (e) => this.toast.fromError(e),
    });
  }
}
