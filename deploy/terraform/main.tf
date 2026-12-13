terraform {
  required_version = ">= 1.5"
  required_providers {
    google = {
      source  = "hashicorp/google"
      version = "~> 7.0"
    }
  }

  backend "gcs" {
    bucket = "prepnote-storage-tfstate"
    prefix = "prepnotes/prod"
  }
}

variable "project_id" { type = string }
variable "region" {
  type    = string
  default = "asia-south1" # Mumbai
}
variable "zone" {
  type    = string
  default = "asia-south1-a"
}
variable "web_cidr" {
  type        = string
  description = "Who can open the app, e.g. 203.0.113.7/32 for only your IP"
}

provider "google" {
  project = var.project_id
  region  = var.region
  zone    = var.zone
}

resource "google_compute_network" "vpc" {
  name                    = "prepnotes-vpc"
  auto_create_subnetworks = false
}

resource "google_compute_subnetwork" "subnet" {
  name          = "prepnotes-subnet"
  network       = google_compute_network.vpc.id
  region        = var.region
  ip_cidr_range = "10.10.0.0/24"
}

resource "google_compute_firewall" "web" {
  name          = "prepnotes-web"
  network       = google_compute_network.vpc.name
  source_ranges = [var.web_cidr]
  target_tags   = ["prepnotes"]
  allow {
    protocol = "tcp"
    ports    = ["80", "443"]
  }
}

# SSH only through Google's Identity-Aware Proxy, not the open internet
resource "google_compute_firewall" "ssh" {
  name          = "prepnotes-ssh"
  network       = google_compute_network.vpc.name
  source_ranges = ["35.235.240.0/20"]
  target_tags   = ["prepnotes"]
  allow {
    protocol = "tcp"
    ports    = ["22"]
  }
}

resource "google_compute_address" "ip" {
  name   = "prepnotes-ip"
  region = var.region
}

resource "google_compute_instance" "vm" {
  name         = "prepnotes-vm"
  machine_type = "e2-standard-2" # 2 vCPU, 8 GB
  tags         = ["prepnotes"]
  metadata = { enable-oslogin = "TRUE" }

  boot_disk {
    initialize_params {
      image = "ubuntu-os-cloud/ubuntu-2404-lts-amd64"
      size  = 30
    }
  }

  network_interface {
    subnetwork = google_compute_subnetwork.subnet.id
    access_config {
      nat_ip = google_compute_address.ip.address
    }
  }

  # installs k3s (a small Kubernetes) on first boot
  metadata_startup_script = "command -v k3s || curl -sfL https://get.k3s.io | sh -"
}

output "public_ip" {
  value = google_compute_address.ip.address
}
