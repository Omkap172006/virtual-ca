import React, { useCallback, useEffect, useRef, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../context/AuthContext';
import { useHrApi } from '../hooks/useHrApi';
import { Alert, Badge, Button, PageHeader } from '../components/ui';
import SalaryManagementView from './hr/SalaryManagementView';
import PayrollRunsView from './hr/PayrollRunsView';
import TaxTdsView from './hr/TaxTdsView';
import PayrollReportsView from './hr/PayrollReportsView';
import EmployeeSelfServiceView from './hr/EmployeeSelfServiceView';
import ExpensesView from './hr/ExpensesView';
import LeaveManagementView from './hr/LeaveManagementView';
import AttendanceManagementView from './hr/AttendanceManagementView';
import {
  DepartmentResponse,
  DesignationResponse,
  EmployeeRequest,
  EmployeeResponse,
  EmployeeSensitiveDetailsResponse,
  EmploymentStatus,
  EmploymentType,
} from '../types/hr';

type HrTab = 'employees' | 'departments' | 'designations' | 'salaryComponents' | 'salaryStructures' | 'salaryAssignments' | 'payrollRuns' | 'taxTds' | 'reports' | 'expenses' | 'leave' | 'attendance';

const EMPLOYMENT_STATUSES: EmploymentStatus[] = ['ACTIVE', 'ON_LEAVE', 'EXITED'];
const EMPLOYMENT_TYPES: EmploymentType[] = ['FULL_TIME', 'PART_TIME', 'CONTRACT', 'INTERN'];

const statusBadgeStyle = (status: EmploymentStatus): React.CSSProperties => {
  switch (status) {
    case 'ACTIVE':
      return { backgroundColor: '#dcfce7', color: '#166534' };
    case 'ON_LEAVE':
      return { backgroundColor: '#fef3c7', color: '#92400e' };
    case 'EXITED':
      return { backgroundColor: '#fee2e2', color: '#991b1b' };
  }
};

export const Payroll: React.FC = () => {
  const { t } = useTranslation();
  const { activeOrgId, userOrganizations } = useAuth();
  const hrApi = useHrApi();

  const currentOrg = userOrganizations.find((o) => o.id === activeOrgId);
  const role = currentOrg?.currentRole?.toUpperCase() || '';
  const canManageHr = role === 'OWNER' || role === 'ADMIN';

  const [activeTab, setActiveTab] = useState<HrTab>('employees');
  const [loading, setLoading] = useState(false);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [successMsg, setSuccessMsg] = useState<string | null>(null);
  const loadSeqRef = useRef(0);

  const [departments, setDepartments] = useState<DepartmentResponse[]>([]);
  const [designations, setDesignations] = useState<DesignationResponse[]>([]);
  const [employees, setEmployees] = useState<EmployeeResponse[]>([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);

  // Filters
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState<'' | EmploymentStatus>('');
  const [deptFilter, setDeptFilter] = useState('');
  const [desigFilter, setDesigFilter] = useState('');

  // Employee profile & reveal
  const [selectedEmployee, setSelectedEmployee] = useState<EmployeeResponse | null>(null);
  const [revealedSensitive, setRevealedSensitive] = useState<EmployeeSensitiveDetailsResponse | null>(null);
  const [nextStatus, setNextStatus] = useState<EmploymentStatus>('ACTIVE');
  const [statusExitDate, setStatusExitDate] = useState('');

  // Employee form
  const [showEmpForm, setShowEmpForm] = useState(false);
  const [editingEmpId, setEditingEmpId] = useState<string | null>(null);
  const [empCode, setEmpCode] = useState('');
  const [firstName, setFirstName] = useState('');
  const [middleName, setMiddleName] = useState('');
  const [lastName, setLastName] = useState('');
  const [dob, setDob] = useState('');
  const [gender, setGender] = useState('');
  const [workEmail, setWorkEmail] = useState('');
  const [personalEmail, setPersonalEmail] = useState('');
  const [phone, setPhone] = useState('');
  const [altPhone, setAltPhone] = useState('');
  const [addressLine1, setAddressLine1] = useState('');
  const [city, setCity] = useState('');
  const [stateCode, setStateCode] = useState('');
  const [pincode, setPincode] = useState('');
  const [departmentId, setDepartmentId] = useState('');
  const [designationId, setDesignationId] = useState('');
  const [joiningDate, setJoiningDate] = useState('');
  const [exitDate, setExitDate] = useState('');
  const [empStatus, setEmpStatus] = useState<EmploymentStatus>('ACTIVE');
  const [empType, setEmpType] = useState<EmploymentType>('FULL_TIME');
  const [workLocation, setWorkLocation] = useState('');
  const [pan, setPan] = useState('');
  const [clearPan, setClearPan] = useState(false);
  const [bankAccountNumber, setBankAccountNumber] = useState('');
  const [bankIfsc, setBankIfsc] = useState('');
  const [bankHolderName, setBankHolderName] = useState('');
  const [clearBankAccount, setClearBankAccount] = useState(false);

  // Department & Designation forms
  const [editingDeptId, setEditingDeptId] = useState<string | null>(null);
  const [deptCode, setDeptCode] = useState('');
  const [deptName, setDeptName] = useState('');
  const [deptDesc, setDeptDesc] = useState('');
  const [deptActive, setDeptActive] = useState(true);

  const [editingDesigId, setEditingDesigId] = useState<string | null>(null);
  const [desigCode, setDesigCode] = useState('');
  const [desigName, setDesigName] = useState('');
  const [desigDesc, setDesigDesc] = useState('');
  const [desigActive, setDesigActive] = useState(true);

  // Reset HR state immediately on organization change to avoid stale cross-tenant data
  useEffect(() => {
    setDepartments([]);
    setDesignations([]);
    setEmployees([]);
    setTotalPages(0);
    setPage(0);
    setSelectedEmployee(null);
    setRevealedSensitive(null);
    setShowEmpForm(false);
    setError(null);
    setSuccessMsg(null);
  }, [activeOrgId]);

  const loadHrData = useCallback(async () => {
    if (!activeOrgId || !canManageHr) return;
    const seq = ++loadSeqRef.current;
    setLoading(true);
    setError(null);
    try {
      const [deptList, desigList, empPage] = await Promise.all([
        hrApi.listDepartments(activeOrgId),
        hrApi.listDesignations(activeOrgId),
        hrApi.searchEmployees(activeOrgId, {
          status: statusFilter,
          departmentId: deptFilter || undefined,
          designationId: desigFilter || undefined,
          search,
          page,
          size: 20,
        }),
      ]);
      if (seq !== loadSeqRef.current) return;
      setDepartments(deptList);
      setDesignations(desigList);
      setEmployees(empPage.content || []);
      setTotalPages(empPage.totalPages || 0);
    } catch (err: unknown) {
      if (seq !== loadSeqRef.current) return;
      setError(err instanceof Error ? err.message : t('hr.errors.loadFailed', 'Failed to load HR data'));
    } finally {
      if (seq === loadSeqRef.current) {
        setLoading(false);
      }
    }
  }, [activeOrgId, canManageHr, deptFilter, desigFilter, hrApi, page, search, statusFilter, t]);

  useEffect(() => {
    loadHrData();
  }, [loadHrData]);

  const resetEmpForm = () => {
    setEditingEmpId(null);
    setEmpCode('');
    setFirstName('');
    setMiddleName('');
    setLastName('');
    setDob('');
    setGender('');
    setWorkEmail('');
    setPersonalEmail('');
    setPhone('');
    setAltPhone('');
    setAddressLine1('');
    setCity('');
    setStateCode('');
    setPincode('');
    setDepartmentId('');
    setDesignationId('');
    setJoiningDate('');
    setExitDate('');
    setEmpStatus('ACTIVE');
    setEmpType('FULL_TIME');
    setWorkLocation('');
    setPan('');
    setClearPan(false);
    setBankAccountNumber('');
    setBankIfsc('');
    setBankHolderName('');
    setClearBankAccount(false);
  };

  const openCreateEmployee = () => {
    resetEmpForm();
    setShowEmpForm(true);
    setError(null);
    setSuccessMsg(null);
  };

  const openEditEmployee = (emp: EmployeeResponse) => {
    setEditingEmpId(emp.id);
    setEmpCode(emp.employeeCode);
    setFirstName(emp.firstName);
    setMiddleName(emp.middleName || '');
    setLastName(emp.lastName);
    setDob(emp.dateOfBirth || '');
    setGender(emp.gender || '');
    setWorkEmail(emp.workEmail);
    setPersonalEmail(emp.personalEmail || '');
    setPhone(emp.phone);
    setAltPhone(emp.alternatePhone || '');
    setAddressLine1(emp.addressLine1 || '');
    setCity(emp.city || '');
    setStateCode(emp.stateCode || '');
    setPincode(emp.pincode || '');
    setDepartmentId(emp.departmentId || '');
    setDesignationId(emp.designationId || '');
    setJoiningDate(emp.joiningDate);
    setExitDate(emp.exitDate || '');
    setEmpStatus(emp.employmentStatus);
    setEmpType(emp.employmentType);
    setWorkLocation(emp.workLocation || '');
    setPan('');
    setClearPan(false);
    setBankAccountNumber('');
    setBankIfsc(emp.bankIfsc || '');
    setBankHolderName(emp.bankAccountHolderName || '');
    setClearBankAccount(false);
    setShowEmpForm(true);
    setError(null);
    setSuccessMsg(null);
  };

  const handleSaveEmployee = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId || !canManageHr || saving) return;
    setSaving(true);
    setError(null);
    setSuccessMsg(null);
    try {
      const payload: EmployeeRequest = {
        employeeCode: empCode.trim().toUpperCase(),
        firstName: firstName.trim(),
        middleName: middleName.trim() || undefined,
        lastName: lastName.trim(),
        dateOfBirth: dob || undefined,
        gender: gender.trim() || undefined,
        workEmail: workEmail.trim(),
        personalEmail: personalEmail.trim() || undefined,
        phone: phone.trim(),
        alternatePhone: altPhone.trim() || undefined,
        addressLine1: addressLine1.trim() || undefined,
        city: city.trim() || undefined,
        stateCode: stateCode.trim() || undefined,
        pincode: pincode.trim() || undefined,
        departmentId: departmentId || undefined,
        designationId: designationId || undefined,
        joiningDate,
        exitDate: exitDate || undefined,
        employmentStatus: empStatus,
        employmentType: empType,
        workLocation: workLocation.trim() || undefined,
        pan: pan.trim() ? pan.trim().toUpperCase() : undefined,
        clearPan: editingEmpId ? clearPan : undefined,
        bankAccountNumber: bankAccountNumber.trim() || undefined,
        bankIfsc: bankIfsc.trim() ? bankIfsc.trim().toUpperCase() : undefined,
        bankAccountHolderName: bankHolderName.trim() || undefined,
        clearBankAccount: editingEmpId ? clearBankAccount : undefined,
      };
      const saved = editingEmpId
        ? await hrApi.updateEmployee(activeOrgId, editingEmpId, payload)
        : await hrApi.createEmployee(activeOrgId, payload);
      setSuccessMsg(
        editingEmpId
          ? t('hr.messages.employeeUpdated', 'Employee {{code}} updated', { code: saved.employeeCode })
          : t('hr.messages.employeeCreated', 'Employee {{code}} created', { code: saved.employeeCode })
      );
      setShowEmpForm(false);
      resetEmpForm();
      if (selectedEmployee?.id === saved.id) {
        setSelectedEmployee(saved);
        setRevealedSensitive(null);
      }
      await loadHrData();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('hr.errors.saveEmployeeFailed', 'Failed to save employee'));
    } finally {
      setSaving(false);
    }
  };

  const handleOpenProfile = (emp: EmployeeResponse) => {
    setSelectedEmployee(emp);
    setRevealedSensitive(null);
    setNextStatus(emp.employmentStatus);
    setStatusExitDate(emp.exitDate || '');
  };

  const handleRevealSensitive = async (emp: EmployeeResponse) => {
    if (!activeOrgId || !canManageHr) return;
    setError(null);
    try {
      const res = await hrApi.revealSensitiveDetails(activeOrgId, emp.id);
      setRevealedSensitive(res);
    } catch (err: unknown) {
      setError(
        err instanceof Error ? err.message : t('hr.errors.revealFailed', 'Failed to reveal sensitive details')
      );
    }
  };

  const handleStatusUpdate = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId || !selectedEmployee || !canManageHr) return;
    if (
      !window.confirm(
        t('hr.confirmStatusChange', 'Change status for {{code}} to {{status}}?', {
          code: selectedEmployee.employeeCode,
          status: nextStatus,
        })
      )
    ) {
      return;
    }
    setSaving(true);
    setError(null);
    setSuccessMsg(null);
    try {
      const updated = await hrApi.updateEmployeeStatus(activeOrgId, selectedEmployee.id, {
        employmentStatus: nextStatus,
        exitDate: statusExitDate || undefined,
      });
      setSelectedEmployee(updated);
      setSuccessMsg(
        t('hr.messages.statusUpdated', 'Updated status for {{code}} to {{status}}', {
          code: updated.employeeCode,
          status: updated.employmentStatus,
        })
      );
      await loadHrData();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('hr.errors.statusFailed', 'Failed to update status'));
    } finally {
      setSaving(false);
    }
  };

  const handleSaveDepartment = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId || !canManageHr || saving) return;
    setSaving(true);
    setError(null);
    setSuccessMsg(null);
    try {
      const payload = {
        code: deptCode.trim().toUpperCase(),
        name: deptName.trim(),
        description: deptDesc.trim() || undefined,
        active: deptActive,
      };
      if (editingDeptId) {
        await hrApi.updateDepartment(activeOrgId, editingDeptId, payload);
        setSuccessMsg(t('hr.messages.departmentUpdated', 'Department updated'));
      } else {
        await hrApi.createDepartment(activeOrgId, payload);
        setSuccessMsg(t('hr.messages.departmentCreated', 'Department created'));
      }
      setEditingDeptId(null);
      setDeptCode('');
      setDeptName('');
      setDeptDesc('');
      setDeptActive(true);
      await loadHrData();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('hr.errors.saveDeptFailed', 'Failed to save department'));
    } finally {
      setSaving(false);
    }
  };

  const handleDeleteDepartment = async (dept: DepartmentResponse) => {
    if (!activeOrgId || !canManageHr) return;
    if (!window.confirm(t('hr.confirmDeleteDept', 'Delete department {{name}}?', { name: dept.name }))) return;
    setError(null);
    setSuccessMsg(null);
    try {
      await hrApi.deleteDepartment(activeOrgId, dept.id);
      setSuccessMsg(t('hr.messages.departmentDeleted', 'Department deleted'));
      await loadHrData();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('hr.errors.deleteDeptFailed', 'Failed to delete department'));
    }
  };

  const handleSaveDesignation = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId || !canManageHr || saving) return;
    setSaving(true);
    setError(null);
    setSuccessMsg(null);
    try {
      const payload = {
        code: desigCode.trim().toUpperCase(),
        name: desigName.trim(),
        description: desigDesc.trim() || undefined,
        active: desigActive,
      };
      if (editingDesigId) {
        await hrApi.updateDesignation(activeOrgId, editingDesigId, payload);
        setSuccessMsg(t('hr.messages.designationUpdated', 'Designation updated'));
      } else {
        await hrApi.createDesignation(activeOrgId, payload);
        setSuccessMsg(t('hr.messages.designationCreated', 'Designation created'));
      }
      setEditingDesigId(null);
      setDesigCode('');
      setDesigName('');
      setDesigDesc('');
      setDesigActive(true);
      await loadHrData();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('hr.errors.saveDesigFailed', 'Failed to save designation'));
    } finally {
      setSaving(false);
    }
  };

  const handleDeleteDesignation = async (desig: DesignationResponse) => {
    if (!activeOrgId || !canManageHr) return;
    if (!window.confirm(t('hr.confirmDeleteDesig', 'Delete designation {{name}}?', { name: desig.name }))) return;
    setError(null);
    setSuccessMsg(null);
    try {
      await hrApi.deleteDesignation(activeOrgId, desig.id);
      setSuccessMsg(t('hr.messages.designationDeleted', 'Designation deleted'));
      await loadHrData();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('hr.errors.deleteDesigFailed', 'Failed to delete designation'));
    }
  };

  if (!canManageHr) {
    return (
      <div className="vca-op-module">
        <PageHeader
          title={t('hr.title', 'Payroll & Employee Management')}
          actions={role ? <Badge variant="neutral">{role}</Badge> : undefined}
        />
        <Alert variant="error">
          {t(
            'hr.restrictedAccess',
            'Access restricted: Only organization OWNER and ADMIN users can view or manage employee records.'
          )}
        </Alert>
        <EmployeeSelfServiceView />
      </div>
    );
  }

  return (
    <div className="vca-op-module">
      <PageHeader
        title={t('hr.title', 'Payroll & Employee Management')}
        description={t('hr.subtitle', 'Manage employee directory, departments, designations, and encrypted statutory/bank details.')}
        actions={role ? <Badge variant="neutral">{role}</Badge> : undefined}
      />

      <div className="vca-op-tabs-card">
        <div className="vca-op-tabs">
          <button
            type="button"
            aria-pressed={activeTab === 'employees'}
            className={`vca-op-tab-btn ${activeTab === 'employees' ? 'active' : ''}`}
            onClick={() => setActiveTab('employees')}
          >
            {t('hr.tabs.employees', 'Employees')}
          </button>
          <button
            type="button"
            aria-pressed={activeTab === 'departments'}
            className={`vca-op-tab-btn ${activeTab === 'departments' ? 'active' : ''}`}
            onClick={() => setActiveTab('departments')}
          >
            {t('hr.tabs.departments', 'Departments')}
          </button>
          <button
            type="button"
            aria-pressed={activeTab === 'designations'}
            className={`vca-op-tab-btn ${activeTab === 'designations' ? 'active' : ''}`}
            onClick={() => setActiveTab('designations')}
          >
            {t('hr.tabs.designations', 'Designations')}
          </button>
          <button
            type="button"
            aria-pressed={activeTab === 'salaryComponents'}
            className={`vca-op-tab-btn ${activeTab === 'salaryComponents' ? 'active' : ''}`}
            onClick={() => setActiveTab('salaryComponents')}
          >
            {t('salary.tabs.components', 'Salary Components')}
          </button>
          <button
            type="button"
            aria-pressed={activeTab === 'salaryStructures'}
            className={`vca-op-tab-btn ${activeTab === 'salaryStructures' ? 'active' : ''}`}
            onClick={() => setActiveTab('salaryStructures')}
          >
            {t('salary.tabs.structures', 'Salary Structures')}
          </button>
          <button
            type="button"
            aria-pressed={activeTab === 'salaryAssignments'}
            className={`vca-op-tab-btn ${activeTab === 'salaryAssignments' ? 'active' : ''}`}
            onClick={() => setActiveTab('salaryAssignments')}
          >
            {t('salary.tabs.assignments', 'Salary Assignments')}
          </button>
          <button
            type="button"
            aria-pressed={activeTab === 'payrollRuns'}
            className={`vca-op-tab-btn ${activeTab === 'payrollRuns' ? 'active' : ''}`}
            onClick={() => setActiveTab('payrollRuns')}
          >
            {t('payroll.tabs.runs', 'Payroll Runs')}
          </button>
          <button
            type="button"
            aria-pressed={activeTab === 'taxTds'}
            className={`vca-op-tab-btn ${activeTab === 'taxTds' ? 'active' : ''}`}
            onClick={() => setActiveTab('taxTds')}
          >
            {t('tds.tabs.taxTds', 'Tax & TDS')}
          </button>
          <button
            type="button"
            aria-pressed={activeTab === 'reports'}
            className={`vca-op-tab-btn ${activeTab === 'reports' ? 'active' : ''}`}
            onClick={() => setActiveTab('reports')}
          >
            {t('payrollReports.tabs.reports', 'Reports & Exports')}
          </button>
          <button
            type="button"
            aria-pressed={activeTab === 'expenses'}
            className={`vca-op-tab-btn ${activeTab === 'expenses' ? 'active' : ''}`}
            onClick={() => setActiveTab('expenses')}
          >
            {t('expenses.tabs.expenses', 'Expenses')}
          </button>
          <button
            type="button"
            aria-pressed={activeTab === 'leave'}
            className={`vca-op-tab-btn ${activeTab === 'leave' ? 'active' : ''}`}
            onClick={() => setActiveTab('leave')}
          >
            {t('leave.tabs.leave', 'Leave')}
          </button>
          <button
            type="button"
            aria-pressed={activeTab === 'attendance'}
            className={`vca-op-tab-btn ${activeTab === 'attendance' ? 'active' : ''}`}
            onClick={() => setActiveTab('attendance')}
          >
            {t('attendance.tabs.attendance', 'Shifts & Attendance')}
          </button>
        </div>
      </div>

      {error && (
        <Alert variant="error">
          <div className="vca-op-alert-row">
            <span>{error}</span>
            <Button variant="secondary" size="sm" onClick={() => loadHrData()}>
              {t('accounting.workspace.retry', 'Retry')}
            </Button>
          </div>
        </Alert>
      )}
      {successMsg && (
        <Alert variant="success" onDismiss={() => setSuccessMsg(null)}>
          {successMsg}
        </Alert>
      )}

      {activeTab === 'employees' && (
        <div>
          {showEmpForm && (
            <div className="content-card" style={{ marginBottom: '16px', border: '2px solid #FF6600' }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '12px' }}>
                <h2 style={{ margin: 0 }}>
                  {editingEmpId ? t('hr.form.editEmployee', 'Edit Employee') : t('hr.form.addEmployee', 'Add Employee')}
                </h2>
                <button type="button" className="btn-secondary btn-sm" onClick={() => setShowEmpForm(false)}>
                  {t('cancel', 'Cancel')}
                </button>
              </div>
              <form onSubmit={handleSaveEmployee} style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(210px, 1fr))', gap: '12px' }}>
                <div>
                  <label htmlFor="emp-code">{t('hr.fields.employeeCode', 'Employee Code')}</label>
                  <input id="emp-code" type="text" value={empCode} onChange={(e) => setEmpCode(e.target.value)} required />
                </div>
                <div>
                  <label htmlFor="emp-first">{t('hr.fields.firstName', 'First Name')}</label>
                  <input id="emp-first" type="text" value={firstName} onChange={(e) => setFirstName(e.target.value)} required />
                </div>
                <div>
                  <label htmlFor="emp-middle">{t('hr.fields.middleName', 'Middle Name')}</label>
                  <input id="emp-middle" type="text" value={middleName} onChange={(e) => setMiddleName(e.target.value)} />
                </div>
                <div>
                  <label htmlFor="emp-last">{t('hr.fields.lastName', 'Last Name')}</label>
                  <input id="emp-last" type="text" value={lastName} onChange={(e) => setLastName(e.target.value)} required />
                </div>
                <div>
                  <label htmlFor="emp-work-email">{t('hr.fields.workEmail', 'Work Email')}</label>
                  <input id="emp-work-email" type="email" value={workEmail} onChange={(e) => setWorkEmail(e.target.value)} required />
                </div>
                <div>
                  <label htmlFor="emp-personal-email">{t('hr.fields.personalEmail', 'Personal Email')}</label>
                  <input id="emp-personal-email" type="email" value={personalEmail} onChange={(e) => setPersonalEmail(e.target.value)} />
                </div>
                <div>
                  <label htmlFor="emp-phone">{t('hr.fields.phone', 'Phone')}</label>
                  <input id="emp-phone" type="text" value={phone} onChange={(e) => setPhone(e.target.value)} required />
                </div>
                <div>
                  <label htmlFor="emp-alt-phone">{t('hr.fields.alternatePhone', 'Alternate Phone')}</label>
                  <input id="emp-alt-phone" type="text" value={altPhone} onChange={(e) => setAltPhone(e.target.value)} />
                </div>
                <div>
                  <label htmlFor="emp-dob">{t('hr.fields.dateOfBirth', 'Date of Birth')}</label>
                  <input id="emp-dob" type="date" value={dob} onChange={(e) => setDob(e.target.value)} />
                </div>
                <div>
                  <label htmlFor="emp-gender">{t('hr.fields.gender', 'Gender')}</label>
                  <input id="emp-gender" type="text" value={gender} onChange={(e) => setGender(e.target.value)} />
                </div>
                <div>
                  <label htmlFor="emp-dept">{t('hr.fields.department', 'Department')}</label>
                  <select id="emp-dept" value={departmentId} onChange={(e) => setDepartmentId(e.target.value)}>
                    <option value="">{t('hr.fields.none', '— None —')}</option>
                    {departments.map((d) => (
                      <option key={d.id} value={d.id} disabled={!d.active && d.id !== departmentId}>
                        {d.name} {!d.active ? `(${t('inventory.inactive', 'Inactive')})` : ''}
                      </option>
                    ))}
                  </select>
                </div>
                <div>
                  <label htmlFor="emp-desig">{t('hr.fields.designation', 'Designation')}</label>
                  <select id="emp-desig" value={designationId} onChange={(e) => setDesignationId(e.target.value)}>
                    <option value="">{t('hr.fields.none', '— None —')}</option>
                    {designations.map((d) => (
                      <option key={d.id} value={d.id} disabled={!d.active && d.id !== designationId}>
                        {d.name} {!d.active ? `(${t('inventory.inactive', 'Inactive')})` : ''}
                      </option>
                    ))}
                  </select>
                </div>
                <div>
                  <label htmlFor="emp-joining">{t('hr.fields.joiningDate', 'Joining Date')}</label>
                  <input id="emp-joining" type="date" value={joiningDate} onChange={(e) => setJoiningDate(e.target.value)} required />
                </div>
                <div>
                  <label htmlFor="emp-exit">{t('hr.fields.exitDate', 'Exit Date')}</label>
                  <input id="emp-exit" type="date" value={exitDate} onChange={(e) => setExitDate(e.target.value)} />
                </div>
                <div>
                  <label htmlFor="emp-status">{t('hr.fields.status', 'Status')}</label>
                  <select id="emp-status" value={empStatus} onChange={(e) => setEmpStatus(e.target.value as EmploymentStatus)}>
                    {EMPLOYMENT_STATUSES.map((s) => (
                      <option key={s} value={s}>{t(`hr.status.${s}`, s)}</option>
                    ))}
                  </select>
                </div>
                <div>
                  <label htmlFor="emp-type">{t('hr.fields.employmentType', 'Employment Type')}</label>
                  <select id="emp-type" value={empType} onChange={(e) => setEmpType(e.target.value as EmploymentType)}>
                    {EMPLOYMENT_TYPES.map((et) => (
                      <option key={et} value={et}>{t(`hr.employmentType.${et}`, et)}</option>
                    ))}
                  </select>
                </div>
                <div>
                  <label htmlFor="emp-location">{t('hr.fields.workLocation', 'Work Location')}</label>
                  <input id="emp-location" type="text" value={workLocation} onChange={(e) => setWorkLocation(e.target.value)} />
                </div>
                <div>
                  <label htmlFor="emp-addr1">{t('hr.fields.addressLine1', 'Address')}</label>
                  <input id="emp-addr1" type="text" value={addressLine1} onChange={(e) => setAddressLine1(e.target.value)} />
                </div>
                <div>
                  <label htmlFor="emp-city">{t('hr.fields.city', 'City')}</label>
                  <input id="emp-city" type="text" value={city} onChange={(e) => setCity(e.target.value)} />
                </div>
                <div>
                  <label htmlFor="emp-state">{t('hr.fields.stateCode', 'State Code')}</label>
                  <input id="emp-state" type="text" maxLength={2} value={stateCode} onChange={(e) => setStateCode(e.target.value)} placeholder="27" />
                </div>
                <div>
                  <label htmlFor="emp-pin">{t('hr.fields.pincode', 'PIN Code')}</label>
                  <input id="emp-pin" type="text" maxLength={6} value={pincode} onChange={(e) => setPincode(e.target.value)} placeholder="411001" />
                </div>
                <div>
                  <label htmlFor="emp-pan">{t('hr.fields.pan', 'PAN (Encrypted)')}</label>
                  <input
                    id="emp-pan"
                    type="text"
                    maxLength={10}
                    value={pan}
                    onChange={(e) => setPan(e.target.value)}
                    placeholder={editingEmpId ? t('hr.fields.leaveBlankKeep', 'Leave blank to keep existing') : 'ABCDE1234F'}
                  />
                  {editingEmpId && (
                    <label style={{ display: 'flex', gap: '6px', marginTop: '4px', fontSize: '0.85em' }}>
                      <input type="checkbox" checked={clearPan} onChange={(e) => setClearPan(e.target.checked)} />
                      {t('hr.fields.clearPan', 'Clear existing PAN')}
                    </label>
                  )}
                </div>
                <div>
                  <label htmlFor="emp-bank-acc">{t('hr.fields.bankAccount', 'Bank Account # (Encrypted)')}</label>
                  <input
                    id="emp-bank-acc"
                    type="text"
                    maxLength={30}
                    value={bankAccountNumber}
                    onChange={(e) => setBankAccountNumber(e.target.value)}
                    placeholder={editingEmpId ? t('hr.fields.leaveBlankKeep', 'Leave blank to keep existing') : ''}
                  />
                  {editingEmpId && (
                    <label style={{ display: 'flex', gap: '6px', marginTop: '4px', fontSize: '0.85em' }}>
                      <input type="checkbox" checked={clearBankAccount} onChange={(e) => setClearBankAccount(e.target.checked)} />
                      {t('hr.fields.clearBank', 'Clear existing bank account')}
                    </label>
                  )}
                </div>
                <div>
                  <label htmlFor="emp-ifsc">{t('hr.fields.bankIfsc', 'IFSC Code')}</label>
                  <input id="emp-ifsc" type="text" maxLength={11} value={bankIfsc} onChange={(e) => setBankIfsc(e.target.value)} placeholder="HDFC0001234" />
                </div>
                <div>
                  <label htmlFor="emp-holder">{t('hr.fields.bankHolder', 'Account Holder Name')}</label>
                  <input id="emp-holder" type="text" value={bankHolderName} onChange={(e) => setBankHolderName(e.target.value)} />
                </div>
                <div style={{ gridColumn: '1 / -1', display: 'flex', gap: '8px' }}>
                  <button type="submit" className="btn-primary" disabled={saving}>
                    {saving ? t('hr.actions.saving', 'Saving...') : t('hr.actions.saveEmployee', 'Save Employee')}
                  </button>
                </div>
              </form>
            </div>
          )}

          {selectedEmployee && (
            <div className="content-card" style={{ marginBottom: '16px', border: '2px solid #FF6600' }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '8px' }}>
                <div>
                  <h2 style={{ margin: 0 }}>
                    {selectedEmployee.employeeCode} — {selectedEmployee.fullName}
                  </h2>
                  <span className="badge" style={statusBadgeStyle(selectedEmployee.employmentStatus)}>
                    {t(`hr.status.${selectedEmployee.employmentStatus}`, selectedEmployee.employmentStatus)}
                  </span>
                </div>
                <div style={{ display: 'flex', gap: '8px' }}>
                  <button type="button" className="btn-secondary btn-sm" onClick={() => openEditEmployee(selectedEmployee)}>
                    {t('gst.common.edit', 'Edit')}
                  </button>
                  <button type="button" className="btn-secondary btn-sm" onClick={() => setSelectedEmployee(null)}>
                    {t('einvoice.actions.close', 'Close')}
                  </button>
                </div>
              </div>
              <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(200px, 1fr))', gap: '10px', marginTop: '12px', fontSize: '0.92em' }}>
                <div><strong>{t('hr.fields.workEmail', 'Work Email')}:</strong> {selectedEmployee.workEmail}</div>
                <div><strong>{t('hr.fields.phone', 'Phone')}:</strong> {selectedEmployee.phone}</div>
                <div><strong>{t('hr.fields.department', 'Department')}:</strong> {selectedEmployee.departmentName || '—'}</div>
                <div><strong>{t('hr.fields.designation', 'Designation')}:</strong> {selectedEmployee.designationName || '—'}</div>
                <div><strong>{t('hr.fields.joiningDate', 'Joining Date')}:</strong> {selectedEmployee.joiningDate}</div>
                <div><strong>{t('hr.fields.exitDate', 'Exit Date')}:</strong> {selectedEmployee.exitDate || '—'}</div>
                <div><strong>{t('hr.fields.workLocation', 'Work Location')}:</strong> {selectedEmployee.workLocation || '—'}</div>
                <div><strong>{t('hr.fields.panMasked', 'PAN')}:</strong> {revealedSensitive?.pan || selectedEmployee.panMasked || '—'}</div>
                <div><strong>{t('hr.fields.bankAccountMasked', 'Bank Account')}:</strong> {revealedSensitive?.bankAccountNumber || selectedEmployee.bankAccountMasked || '—'}</div>
                <div><strong>{t('hr.fields.bankIfsc', 'IFSC Code')}:</strong> {selectedEmployee.bankIfsc || '—'}</div>
              </div>

              {(selectedEmployee.hasPan || selectedEmployee.hasBankAccount) && !revealedSensitive && (
                <div style={{ marginTop: '10px' }}>
                  <button type="button" className="btn-secondary btn-sm" onClick={() => handleRevealSensitive(selectedEmployee)}>
                    {t('hr.actions.revealSensitive', 'Reveal Sensitive Details')}
                  </button>
                </div>
              )}

              <form onSubmit={handleStatusUpdate} style={{ display: 'flex', gap: '10px', alignItems: 'flex-end', flexWrap: 'wrap', marginTop: '14px', paddingTop: '12px', borderTop: '1px solid #e2e8f0' }}>
                <div>
                  <label htmlFor="emp-next-status">{t('hr.fields.updateStatus', 'Update Status')}</label>
                  <select id="emp-next-status" value={nextStatus} onChange={(e) => setNextStatus(e.target.value as EmploymentStatus)}>
                    {EMPLOYMENT_STATUSES.map((s) => (
                      <option key={s} value={s}>{t(`hr.status.${s}`, s)}</option>
                    ))}
                  </select>
                </div>
                {nextStatus === 'EXITED' && (
                  <div>
                    <label htmlFor="emp-status-exit">{t('hr.fields.exitDate', 'Exit Date')}</label>
                    <input id="emp-status-exit" type="date" value={statusExitDate} onChange={(e) => setStatusExitDate(e.target.value)} />
                  </div>
                )}
                <button type="submit" className="btn-primary btn-sm" disabled={saving}>
                  {t('hr.actions.applyStatus', 'Apply Status')}
                </button>
              </form>
            </div>
          )}

          <div className="content-card">
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '10px', marginBottom: '12px' }}>
              <h2 style={{ margin: 0 }}>{t('hr.directory.title', 'Employee Directory')}</h2>
              <button type="button" className="btn-primary" onClick={openCreateEmployee}>
                {t('hr.form.addEmployee', 'Add Employee')}
              </button>
            </div>
            <div style={{ display: 'flex', gap: '10px', flexWrap: 'wrap', marginBottom: '12px' }}>
              <input
                type="search"
                value={search}
                onChange={(e) => {
                  setSearch(e.target.value);
                  setPage(0);
                }}
                placeholder={t('hr.filters.search', 'Search code, name, or email...')}
                aria-label={t('hr.filters.search', 'Search code, name, or email...')}
                style={{ minWidth: '220px' }}
              />
              <select
                value={statusFilter}
                onChange={(e) => {
                  setStatusFilter(e.target.value as '' | EmploymentStatus);
                  setPage(0);
                }}
                aria-label={t('hr.fields.status', 'Status')}
              >
                <option value="">{t('hr.filters.allStatuses', 'All Statuses')}</option>
                {EMPLOYMENT_STATUSES.map((s) => (
                  <option key={s} value={s}>{t(`hr.status.${s}`, s)}</option>
                ))}
              </select>
              <select
                value={deptFilter}
                onChange={(e) => {
                  setDeptFilter(e.target.value);
                  setPage(0);
                }}
                aria-label={t('hr.fields.department', 'Department')}
              >
                <option value="">{t('hr.filters.allDepartments', 'All Departments')}</option>
                {departments.map((d) => (
                  <option key={d.id} value={d.id}>{d.name}</option>
                ))}
              </select>
              <select
                value={desigFilter}
                onChange={(e) => {
                  setDesigFilter(e.target.value);
                  setPage(0);
                }}
                aria-label={t('hr.fields.designation', 'Designation')}
              >
                <option value="">{t('hr.filters.allDesignations', 'All Designations')}</option>
                {designations.map((d) => (
                  <option key={d.id} value={d.id}>{d.name}</option>
                ))}
              </select>
            </div>

            {loading ? (
              <p>{t('loading', 'Loading...')}</p>
            ) : employees.length === 0 ? (
              <p style={{ color: '#64748b' }}>{t('hr.directory.empty', 'No employees found.')}</p>
            ) : (
              <div className="table-responsive">
                <table className="data-table">
                  <thead>
                    <tr>
                      <th>{t('hr.fields.employeeCode', 'Employee Code')}</th>
                      <th>{t('hr.fields.name', 'Name')}</th>
                      <th>{t('hr.fields.department', 'Department')}</th>
                      <th>{t('hr.fields.designation', 'Designation')}</th>
                      <th>{t('hr.fields.status', 'Status')}</th>
                      <th>{t('hr.fields.panMasked', 'PAN')}</th>
                      <th>{t('hr.fields.bankAccountMasked', 'Bank Account')}</th>
                      <th>{t('einvoice.table.actions', 'Actions')}</th>
                    </tr>
                  </thead>
                  <tbody>
                    {employees.map((emp) => (
                      <tr key={emp.id}>
                        <td><strong>{emp.employeeCode}</strong></td>
                        <td>
                          <div>{emp.fullName}</div>
                          <small style={{ color: '#64748b' }}>{emp.workEmail}</small>
                        </td>
                        <td>{emp.departmentName || '—'}</td>
                        <td>{emp.designationName || '—'}</td>
                        <td>
                          <span className="badge" style={statusBadgeStyle(emp.employmentStatus)}>
                            {t(`hr.status.${emp.employmentStatus}`, emp.employmentStatus)}
                          </span>
                        </td>
                        <td>{emp.panMasked || '—'}</td>
                        <td>{emp.bankAccountMasked || '—'}</td>
                        <td>
                          <div style={{ display: 'flex', gap: '6px' }}>
                            <button type="button" className="btn-secondary btn-sm" onClick={() => handleOpenProfile(emp)}>
                              {t('hr.actions.profile', 'Profile')}
                            </button>
                            <button type="button" className="btn-secondary btn-sm" onClick={() => openEditEmployee(emp)}>
                              {t('gst.common.edit', 'Edit')}
                            </button>
                          </div>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}

            {totalPages > 1 && (
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginTop: '12px' }}>
                <button type="button" className="btn-secondary btn-sm" disabled={page === 0} onClick={() => setPage((p) => Math.max(0, p - 1))}>
                  {t('einvoice.pagination.prev', 'Previous')}
                </button>
                <span>{t('einvoice.pagination.pageOf', 'Page {{page}} of {{total}}', { page: page + 1, total: totalPages })}</span>
                <button type="button" className="btn-secondary btn-sm" disabled={page + 1 >= totalPages} onClick={() => setPage((p) => p + 1)}>
                  {t('einvoice.pagination.next', 'Next')}
                </button>
              </div>
            )}
          </div>
        </div>
      )}

      {activeTab === 'departments' && (
        <div className="content-card">
          <h2 style={{ marginTop: 0 }}>{t('hr.departments.title', 'Department Management')}</h2>
          <form onSubmit={handleSaveDepartment} style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(180px, 1fr))', gap: '10px', alignItems: 'end', marginBottom: '16px' }}>
            <div>
              <label htmlFor="dept-code">{t('hr.fields.code', 'Code')}</label>
              <input id="dept-code" type="text" value={deptCode} onChange={(e) => setDeptCode(e.target.value)} required />
            </div>
            <div>
              <label htmlFor="dept-name">{t('hr.fields.name', 'Name')}</label>
              <input id="dept-name" type="text" value={deptName} onChange={(e) => setDeptName(e.target.value)} required />
            </div>
            <div>
              <label htmlFor="dept-desc">{t('hr.fields.description', 'Description')}</label>
              <input id="dept-desc" type="text" value={deptDesc} onChange={(e) => setDeptDesc(e.target.value)} />
            </div>
            <label style={{ display: 'flex', alignItems: 'center', gap: '6px' }}>
              <input type="checkbox" checked={deptActive} onChange={(e) => setDeptActive(e.target.checked)} />
              {t('inventory.active', 'Active')}
            </label>
            <div style={{ display: 'flex', gap: '6px' }}>
              <button type="submit" className="btn-primary" disabled={saving}>
                {editingDeptId ? t('hr.actions.update', 'Update') : t('hr.actions.create', 'Create')}
              </button>
              {editingDeptId && (
                <button type="button" className="btn-secondary" onClick={() => { setEditingDeptId(null); setDeptCode(''); setDeptName(''); setDeptDesc(''); setDeptActive(true); }}>
                  {t('cancel', 'Cancel')}
                </button>
              )}
            </div>
          </form>

          {departments.length === 0 ? (
            <p style={{ color: '#64748b' }}>{t('hr.departments.empty', 'No departments configured yet.')}</p>
          ) : (
            <table className="data-table">
              <thead>
                <tr>
                  <th>{t('hr.fields.code', 'Code')}</th>
                  <th>{t('hr.fields.name', 'Name')}</th>
                  <th>{t('hr.fields.status', 'Status')}</th>
                  <th>{t('einvoice.table.actions', 'Actions')}</th>
                </tr>
              </thead>
              <tbody>
                {departments.map((d) => (
                  <tr key={d.id}>
                    <td><strong>{d.code}</strong></td>
                    <td>{d.name}</td>
                    <td>{d.active ? t('inventory.active', 'Active') : t('inventory.inactive', 'Inactive')}</td>
                    <td>
                      <div style={{ display: 'flex', gap: '6px' }}>
                        <button type="button" className="btn-secondary btn-sm" onClick={() => { setEditingDeptId(d.id); setDeptCode(d.code); setDeptName(d.name); setDeptDesc(d.description || ''); setDeptActive(d.active); }}>
                          {t('gst.common.edit', 'Edit')}
                        </button>
                        <button type="button" className="btn-secondary btn-sm" onClick={() => handleDeleteDepartment(d)}>
                          {t('hr.actions.delete', 'Delete')}
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      )}

      {activeTab === 'designations' && (
        <div className="content-card">
          <h2 style={{ marginTop: 0 }}>{t('hr.designations.title', 'Designation Management')}</h2>
          <form onSubmit={handleSaveDesignation} style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(180px, 1fr))', gap: '10px', alignItems: 'end', marginBottom: '16px' }}>
            <div>
              <label htmlFor="desig-code">{t('hr.fields.code', 'Code')}</label>
              <input id="desig-code" type="text" value={desigCode} onChange={(e) => setDesigCode(e.target.value)} required />
            </div>
            <div>
              <label htmlFor="desig-name">{t('hr.fields.name', 'Name')}</label>
              <input id="desig-name" type="text" value={desigName} onChange={(e) => setDesigName(e.target.value)} required />
            </div>
            <div>
              <label htmlFor="desig-desc">{t('hr.fields.description', 'Description')}</label>
              <input id="desig-desc" type="text" value={desigDesc} onChange={(e) => setDesigDesc(e.target.value)} />
            </div>
            <label style={{ display: 'flex', alignItems: 'center', gap: '6px' }}>
              <input type="checkbox" checked={desigActive} onChange={(e) => setDesigActive(e.target.checked)} />
              {t('inventory.active', 'Active')}
            </label>
            <div style={{ display: 'flex', gap: '6px' }}>
              <button type="submit" className="btn-primary" disabled={saving}>
                {editingDesigId ? t('hr.actions.update', 'Update') : t('hr.actions.create', 'Create')}
              </button>
              {editingDesigId && (
                <button type="button" className="btn-secondary" onClick={() => { setEditingDesigId(null); setDesigCode(''); setDesigName(''); setDesigDesc(''); setDesigActive(true); }}>
                  {t('cancel', 'Cancel')}
                </button>
              )}
            </div>
          </form>

          {designations.length === 0 ? (
            <p style={{ color: '#64748b' }}>{t('hr.designations.empty', 'No designations configured yet.')}</p>
          ) : (
            <table className="data-table">
              <thead>
                <tr>
                  <th>{t('hr.fields.code', 'Code')}</th>
                  <th>{t('hr.fields.name', 'Name')}</th>
                  <th>{t('hr.fields.status', 'Status')}</th>
                  <th>{t('einvoice.table.actions', 'Actions')}</th>
                </tr>
              </thead>
              <tbody>
                {designations.map((d) => (
                  <tr key={d.id}>
                    <td><strong>{d.code}</strong></td>
                    <td>{d.name}</td>
                    <td>{d.active ? t('inventory.active', 'Active') : t('inventory.inactive', 'Inactive')}</td>
                    <td>
                      <div style={{ display: 'flex', gap: '6px' }}>
                        <button type="button" className="btn-secondary btn-sm" onClick={() => { setEditingDesigId(d.id); setDesigCode(d.code); setDesigName(d.name); setDesigDesc(d.description || ''); setDesigActive(d.active); }}>
                          {t('gst.common.edit', 'Edit')}
                        </button>
                        <button type="button" className="btn-secondary btn-sm" onClick={() => handleDeleteDesignation(d)}>
                          {t('hr.actions.delete', 'Delete')}
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      )}
      {(activeTab === 'salaryComponents' || activeTab === 'salaryStructures' || activeTab === 'salaryAssignments') && (
        <SalaryManagementView
          mode={
            activeTab === 'salaryComponents'
              ? 'components'
              : activeTab === 'salaryStructures'
                ? 'structures'
                : 'assignments'
          }
          employees={employees}
          onError={setError}
          onSuccess={setSuccessMsg}
        />
      )}
      {activeTab === 'payrollRuns' && (
        <PayrollRunsView onError={setError} onSuccess={setSuccessMsg} />
      )}
      {activeTab === 'taxTds' && (
        <TaxTdsView employees={employees} onError={setError} onSuccess={setSuccessMsg} />
      )}
      {activeTab === 'reports' && (
        <PayrollReportsView onError={setError} onSuccess={setSuccessMsg} />
      )}
      {activeTab === 'expenses' && (
        <ExpensesView employees={employees} onError={setError} onSuccess={setSuccessMsg} />
      )}
      {activeTab === 'leave' && (
        <LeaveManagementView employees={employees} onError={setError} onSuccess={setSuccessMsg} />
      )}
      {activeTab === 'attendance' && (
        <AttendanceManagementView
          employees={employees}
          departments={departments}
          onError={setError}
          onSuccess={setSuccessMsg}
        />
      )}
    </div>
  );
};

export default Payroll;
