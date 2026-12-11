export type PageResponse<T> = {
  items: T[];
  page: number;
  size: number;
  totalItems: number;
  totalPages: number;
};

export type AuthSession = {
  accessToken: string;
  tokenType: string;
  expiresIn: number;
  userId: string;
  email: string;
};

export type Organization = {
  id: string;
  name: string;
  slug: string;
};

export type Asset = {
  id: string;
  assetTag: string;
  name: string;
  category: string | null;
  location: string | null;
  status: "ACTIVE" | "UNDER_MAINTENANCE" | "INACTIVE" | "RETIRED";
  condition: "EXCELLENT" | "GOOD" | "FAIR" | "POOR" | "CRITICAL";
  purchaseDate: string | null;
  warrantyExpiration: string | null;
  createdAt: string;
  updatedAt: string;
};

export type MaintenanceRequest = {
  id: string;
  reporterId: string;
  assetId: string | null;
  title: string;
  description: string;
  category: string;
  priority: "LOW" | "MEDIUM" | "HIGH" | "CRITICAL";
  status: "SUBMITTED" | "UNDER_REVIEW" | "APPROVED" | "REJECTED" | "IN_PROGRESS" | "RESOLVED" | "CLOSED";
  rejectionReason: string | null;
  resolutionNotes: string | null;
  version: number;
  submittedAt: string;
  updatedAt: string;
};

export type WorkOrder = {
  id: string;
  maintenanceRequestId: string;
  description: string;
  priority: "LOW" | "MEDIUM" | "HIGH" | "CRITICAL";
  status: "OPEN" | "ASSIGNED" | "IN_PROGRESS" | "PENDING_VERIFICATION" | "COMPLETED" | "CANCELLED";
  dueAt: string | null;
  completionNotes: string | null;
  version: number;
  assignments: Array<{ memberId: string; userId: string; fullName: string }>;
  createdAt: string;
  updatedAt: string;
};

export type OrganizationMember = {
  id: string;
  userId: string;
  email: string;
  fullName: string;
  roleCode: "ORG_ADMIN" | "OPERATIONS_MANAGER" | "SUPERVISOR" | "TECHNICIAN" | "AUDITOR";
};
