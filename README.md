# sample-web-app

A small web app for the **GitOps Platform on EKS with Image Scanning and Signing** lab
(Lab 01, kubernetes, in the `cloud-infra-labs` repository): users store items and later
retrieve or update them, through a web page or the REST API behind it. The items are kept in
Amazon DynamoDB.

This repository holds only the app: its code, tests, Dockerfile, and its CI and release
workflows. What runs in the cluster (the Kubernetes manifests) lives in a separate GitOps
repository, `eks-platform-gitops`.

## What it does

| Method and path | What it does |
|---|---|
| `GET /` | The web page: a table of the items, with add and edit, and the running version at the top |
| `GET /items` | List all items, oldest first |
| `POST /items` | Create an item: `{"name": "...", "description": "..."}` (name 1–100 characters, description up to 500) |
| `GET /items/{id}` | Get one item |
| `PUT /items/{id}` | Update an item (same body as `POST`) |
| `GET /info` | `{"app": "sample-web-app", "version": "...", "commit": "..."}` |
| `GET /healthz` | `ok`, for the Kubernetes probes and the load balancer. It doesn't touch DynamoDB, so a DynamoDB problem never makes the pods look dead |

Errors are short JSON messages, e.g. `{"error": "item not found"}` (404). If DynamoDB can't be
reached, the API answers `503` with `{"error": "storage unavailable, try again"}`.

An item looks like this; the ID is a random UUID, and the times are UTC:

```json
{"id":"6fe19632-5b45-4ab2-9d5b-1378c50ac329","name":"Book","description":"Finished",
 "createdAt":"2026-11-28T10:21:37.292Z","updatedAt":"2026-11-28T10:21:37.523Z"}
```

## Configuration

| Environment variable | Meaning | Default |
|---|---|---|
| `TABLE_NAME` | The DynamoDB table (partition key `id`, a string) | `sample-web-app-items` |
| `AWS_REGION` | The table's region | — (required) |
| `APP_VERSION` | The release version shown at `/info`; the Kubernetes Deployment sets it | `dev` |
| `APP_COMMIT` | The commit the image was built from; set when the image is built (`--build-arg APP_COMMIT=…`) | `local` |
| `DYNAMODB_ENDPOINT` | Only for running on your machine: the DynamoDB Local address | empty (the real DynamoDB) |

AWS credentials come from the environment. In the cluster, EKS Pod Identity gives the pod
short-lived credentials for an IAM role that can only use this one table.

## Code

```
src/main/java/com/example/webapp/
├── SampleWebApp.java        starts the app
├── ItemController.java      the REST API, /info, /healthz
├── ItemRequest.java         request body + validation
├── Item.java                an item, as returned by the API
├── ItemStore.java           where items are kept (interface)
├── DynamoItemStore.java     ItemStore on DynamoDB (Scan, GetItem, PutItem, UpdateItem)
├── ItemMapping.java         Item <-> DynamoDB attributes
├── DynamoConfig.java        the DynamoDB client
└── ApiErrors.java           errors -> {"error": "..."}
src/main/resources/
├── application.properties
└── static/index.html        the web page (plain HTML and JavaScript, no libraries)
src/test/java/com/example/webapp/   12 tests: the API (against an in-memory store), the DynamoDB mapping, the page
```

Stack: Java 25 (Amazon Corretto), Spring Boot 4.2, AWS SDK for Java v2 (2.59), built with Maven 3.9.

## Build the image (runs the tests)

Needs [Docker Desktop](https://docs.docker.com/desktop/setup/install/mac-install/). From this
folder:

```bash
docker build --build-arg APP_COMMIT=local -t sample-web-app:local .
```

Expected (near the end): `Tests run: 12, Failures: 0, Errors: 0, Skipped: 0`, then
`BUILD SUCCESS`. A `WARN ... Storage error: SdkClientException` line is expected: one test
simulates DynamoDB being down.

The image runs as a non-root user (`10001`) and works with a read-only root file system, as
long as `/tmp` is writable (an `emptyDir` volume in Kubernetes).

## CI and releases

| Workflow | Runs on | What it does |
|---|---|---|
| [`ci.yml`](.github/workflows/ci.yml) | every pull request | Builds the image, which runs the tests. No AWS access |
| | a push to `main` | The same, then pushes the image to ECR `candidate`, tagged with the commit ID. Amazon Inspector scans it. **Deploys nothing** |
| [`release.yml`](.github/workflows/release.yml) | a version tag, e.g. `v1.2.0` | Waits for that commit's scan and **stops on any critical vulnerability**; copies the same image (same digest) to ECR `release` as `1.2.0`, where ECR signs it with AWS Signer; creates a GitHub Release; opens a pull request in `eks-platform-gitops` that sets `1.2.0` and the digest in the dev overlay, and merges it. Argo CD then deploys it |

To release the latest commit of `main` (after its CI run has finished):

```bash
git switch main && git pull
git tag v1.2.0
git push origin v1.2.0
```

A version can be released only once: the `release` repository's tags can't be overwritten.

**Settings the workflows need** (**Settings → Secrets and variables → Actions**). The role ARNs
contain the AWS account ID, so they are kept here, never in a file:

| Name | Kind | Value |
|---|---|---|
| `AWS_CI_ROLE_ARN` | Variable | Terraform output `github_ci_role_arn` (can only push to `candidate`, only from `main`) |
| `AWS_RELEASE_ROLE_ARN` | Variable | Terraform output `github_release_role_arn` (only from `v*` tags) |
| `GITOPS_APP_CLIENT_ID` | Variable | The GitHub App's client ID |
| `GITOPS_APP_PRIVATE_KEY` | Secret | The GitHub App's private key (the only stored secret) |

The GitHub App has two permissions, **Contents** and **Pull requests** (read and write), and is
installed only on `eks-platform-gitops`. The lab guide in `cloud-infra-labs` has the full setup.

## Run it on your machine with DynamoDB Local

Needs Docker and the [AWS CLI](https://docs.aws.amazon.com/cli/latest/userguide/getting-started-install.html)
(only to create the table; nothing is sent to AWS). The `local` credentials below are dummy
values that DynamoDB Local requires but ignores.

Start DynamoDB Local and create the table:

```bash
docker network create sample-net
docker run -d --name dynamodb --network sample-net -p 8000:8000 \
  public.ecr.aws/aws-dynamodb-local/aws-dynamodb-local:3.3.2
AWS_ACCESS_KEY_ID=local AWS_SECRET_ACCESS_KEY=local aws dynamodb create-table \
  --table-name sample-web-app-items \
  --attribute-definitions AttributeName=id,AttributeType=S \
  --key-schema AttributeName=id,KeyType=HASH \
  --billing-mode PAY_PER_REQUEST \
  --endpoint-url http://localhost:8000 --region ap-northeast-1 \
  --query "TableDescription.TableStatus" --output text
```

Expected: `ACTIVE`.

Start the app, the way it runs in the cluster (non-root, read-only root file system):

```bash
docker run -d --name sample-web-app --network sample-net -p 8086:8080 \
  --read-only --tmpfs /tmp \
  -e DYNAMODB_ENDPOINT=http://dynamodb:8000 -e AWS_REGION=ap-northeast-1 \
  -e AWS_ACCESS_KEY_ID=local -e AWS_SECRET_ACCESS_KEY=local \
  -e TABLE_NAME=sample-web-app-items \
  sample-web-app:local
```

After about 10 seconds, try it:

**Via browser:** open http://localhost:8086/. Expected: the **Items** page with
`sample-web-app · dev (local)` at the top. Add an item, then **Edit** and **Save** it.

**Via CLI:**

```bash
curl -s localhost:8086/info
curl -s -X POST localhost:8086/items -H 'Content-Type: application/json' -d '{"name":"Book","description":"Read later"}'
curl -s localhost:8086/items
```

Expected:

```
{"version":"dev","app":"sample-web-app","commit":"local"}
{"id":"…","name":"Book","description":"Read later","createdAt":"…","updatedAt":"…"}
[{"id":"…","name":"Book","description":"Read later","createdAt":"…","updatedAt":"…"}]
```

Clean up:

```bash
docker rm -f sample-web-app dynamodb
docker network rm sample-net
```
