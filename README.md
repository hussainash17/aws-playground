# 🚀 AWS Playground: Mastering AWS with LocalStack

Welcome to your personal **AWS Playground**! This repository is dedicated to exploring, experimenting, and mastering various Amazon Web Services (AWS) in a localized, cost-effective, and rapid development environment using **LocalStack**.

> "The best way to learn AWS is by building. The best way to build without a bill is LocalStack."

---

## 🏗️ Why LocalStack?

LocalStack provides a fully functional local AWS cloud stack. It allows you to:
- **Save Costs**: Avoid AWS's "Pay-as-you-go" surprises.
- **Iterate Faster**: No network latency or cloud provisioning time.
- **Experiment Safely**: A local sandbox where you can't break production.
- **Offline Development**: Work on AWS integrations even without internet.

---

## 🗺️ The Learning Roadmap

This roadmap covers the most essential AWS services, grouped by their core functions.

### 🛡️ Core & Foundation
- [ ] **IAM** (Identity & Access Management) - Users, Groups, Roles, Policies.
- [ ] **VPC** (Virtual Private Cloud) - Subnets, Route Tables, Gateways.

### 📦 Storage & Databases
- [ ] **S3** (Simple Storage Service) - Buckets, Objects, Lifecycle Policies.
- [ ] **DynamoDB** - NoSQL Database, Tables, CRUD Operations.
- [ ] **RDS** (Relational Database Service) - MySQL/PostgreSQL instances (Aurora local).

### ⚡ Compute & Serverless
- [ ] **Lambda** - Serverless Functions, Triggers, Runtimes.
- [ ] **API Gateway** - REST & HTTP APIs, Routing, Integration.
- [ ] **Step Functions** - Workflow Orchestration.

### 📨 Messaging & Events
- [ ] **SQS** (Simple Queue Service) - Queues, Message Handling.
- [ ] **SNS** (Simple Notification Service) - Topics, Subscriptions.
- [ ] **EventBridge** - Event-Driven Architecture.

---

## ✅ Progress Tracker

Track your completed labs and experiments here. This list will be updated continuously as you progress!

| Service | Task | Status |
| :--- | :--- | :---: |
| **S3** | Create a bucket and upload a file | ⬜ |
| **Lambda** | Deploy a "Hello World" function | ⬜ |
| **DynamoDB** | Create a table and insert an item | ⬜ |
| **SQS** | Send and receive messages from a queue | ⬜ |
| **API Gateway** | Trigger a Lambda via HTTP request | ⬜ |

---

## 🛠️ Getting Started

### Prerequisites
Make sure you have the following installed:
1. **Docker**: Essential for running the LocalStack container.
2. **LocalStack CLI**: `pip install localstack`
3. **AWS CLI (awslocal wrapper)**: `pip install awscli-local`

### Running LocalStack
Start the local stack with the following command:
```bash
localstack start -d
```

### Deploying Resources
Always use `awslocal` instead of `aws` to ensure commands are routed to your local container.
```bash
awslocal s3 mb s3://my-test-bucket
```

---

## 📈 Future Tasks
- [ ] Implement a full serverless web application locally.
- [ ] Explore Infrastructure as Code (IaC) with CDK/Terraform and LocalStack.
- [ ] Deep dive into AWS Security and Networking.

---
*Stay curious, keep building.*
