import { ComponentFixture, TestBed } from '@angular/core/testing';

import { DragZoneFile } from './drag-zone-file';

describe('DragZoneFile', () => {
  let component: DragZoneFile;
  let fixture: ComponentFixture<DragZoneFile>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [DragZoneFile]
    })
    .compileComponents();

    fixture = TestBed.createComponent(DragZoneFile);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
