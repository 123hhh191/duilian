-- Public demonstration snapshot. No private database rows or credentials.

/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `SPRING_SESSION` (
  `PRIMARY_ID` char(36) NOT NULL,
  `SESSION_ID` char(36) NOT NULL,
  `CREATION_TIME` bigint NOT NULL,
  `LAST_ACCESS_TIME` bigint NOT NULL,
  `MAX_INACTIVE_INTERVAL` int NOT NULL,
  `EXPIRY_TIME` bigint NOT NULL,
  `PRINCIPAL_NAME` varchar(100) DEFAULT NULL,
  PRIMARY KEY (`PRIMARY_ID`),
  UNIQUE KEY `SPRING_SESSION_IX1` (`SESSION_ID`),
  KEY `SPRING_SESSION_IX2` (`EXPIRY_TIME`),
  KEY `SPRING_SESSION_IX3` (`PRINCIPAL_NAME`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci ROW_FORMAT=DYNAMIC;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `SPRING_SESSION_ATTRIBUTES` (
  `SESSION_PRIMARY_ID` char(36) NOT NULL,
  `ATTRIBUTE_NAME` varchar(200) NOT NULL,
  `ATTRIBUTE_BYTES` blob NOT NULL,
  PRIMARY KEY (`SESSION_PRIMARY_ID`,`ATTRIBUTE_NAME`),
  CONSTRAINT `fk_session_attribute_session` FOREIGN KEY (`SESSION_PRIMARY_ID`) REFERENCES `SPRING_SESSION` (`PRIMARY_ID`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci ROW_FORMAT=DYNAMIC;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `account` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `login_name` varchar(100) NOT NULL,
  `password_hash` varchar(255) NOT NULL,
  `role` enum('USER','ADMIN') NOT NULL DEFAULT 'USER',
  `status` enum('ACTIVE','BANNED') NOT NULL DEFAULT 'ACTIVE',
  `created_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `updated_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  `nickname` varchar(64) DEFAULT NULL,
  `avatar_url` varchar(1024) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_account_login` (`login_name`),
  KEY `ix_account_role_created` (`role`,`created_at`,`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `account_follow` (
  `follower_id` bigint NOT NULL,
  `followed_id` bigint NOT NULL,
  `created_at` timestamp(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`follower_id`,`followed_id`),
  KEY `followed_id` (`followed_id`),
  KEY `ix_following_created` (`follower_id`,`created_at`,`followed_id`),
  CONSTRAINT `account_follow_ibfk_1` FOREIGN KEY (`follower_id`) REFERENCES `account` (`id`),
  CONSTRAINT `account_follow_ibfk_2` FOREIGN KEY (`followed_id`) REFERENCES `account` (`id`),
  CONSTRAINT `account_follow_chk_1` CHECK ((`follower_id` <> `followed_id`))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `active_model` (
  `id` tinyint NOT NULL DEFAULT '1',
  `model_config_id` bigint NOT NULL,
  `updated_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  KEY `fk_active_model_config` (`model_config_id`),
  CONSTRAINT `fk_active_model_config` FOREIGN KEY (`model_config_id`) REFERENCES `model_config` (`id`),
  CONSTRAINT `ck_active_model_singleton` CHECK ((`id` = 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `admin_action_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `operator_id` bigint NOT NULL,
  `action_code` varchar(64) NOT NULL,
  `target_type` varchar(64) NOT NULL,
  `target_id` bigint NOT NULL,
  `reason` text NOT NULL,
  `detail_json` json DEFAULT NULL,
  `created_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  KEY `ix_admin_action_target` (`target_type`,`target_id`,`created_at`,`id`),
  KEY `ix_admin_action_operator` (`operator_id`,`created_at`,`id`),
  CONSTRAINT `fk_admin_action_operator` FOREIGN KEY (`operator_id`) REFERENCES `account` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `banned_word` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `word` varchar(255) NOT NULL,
  `normalized_word` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin NOT NULL,
  `enabled` tinyint(1) NOT NULL DEFAULT '1',
  `created_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `updated_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_banned_word_normalized` (`normalized_word`),
  KEY `ix_banned_word_enabled` (`enabled`,`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `comment` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `work_id` bigint NOT NULL,
  `author_id` bigint NOT NULL,
  `publication_generation` bigint unsigned NOT NULL,
  `body` text NOT NULL,
  `status` enum('PENDING','APPROVED','REJECTED','FAILED') NOT NULL DEFAULT 'PENDING',
  `created_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `reviewed_at` datetime(6) DEFAULT NULL,
  `deleted_at` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `ix_comment_visible` (`work_id`,`status`,`deleted_at`,`created_at`,`id`),
  KEY `fk_comment_author` (`author_id`),
  CONSTRAINT `fk_comment_author` FOREIGN KEY (`author_id`) REFERENCES `account` (`id`),
  CONSTRAINT `fk_comment_work` FOREIGN KEY (`work_id`) REFERENCES `work` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `creation_task` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `account_id` bigint NOT NULL,
  `model_config_id` bigint NOT NULL,
  `mode` enum('KEYWORDS','CONTINUE','EXPAND','ANALYZE') NOT NULL,
  `status` enum('PENDING','RUNNING','SUCCEEDED','FAILED') NOT NULL DEFAULT 'PENDING',
  `input_json` json NOT NULL,
  `result_json` json DEFAULT NULL,
  `prompt_version` varchar(64) NOT NULL,
  `rhyme_data_version` varchar(64) DEFAULT NULL,
  `rule_version` varchar(64) DEFAULT NULL,
  `attempt_count` int unsigned NOT NULL DEFAULT '0',
  `available_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `lease_until` datetime(6) DEFAULT NULL,
  `claim_token` binary(16) DEFAULT NULL,
  `error_code` varchar(64) DEFAULT NULL,
  `error_detail` text,
  `created_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `finished_at` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `ix_creation_account` (`account_id`,`created_at`,`id`),
  KEY `ix_creation_available` (`status`,`available_at`,`id`),
  KEY `ix_creation_lease` (`status`,`lease_until`,`id`),
  KEY `ix_creation_finished` (`finished_at`,`id`),
  KEY `fk_creation_model` (`model_config_id`),
  CONSTRAINT `fk_creation_account` FOREIGN KEY (`account_id`) REFERENCES `account` (`id`),
  CONSTRAINT `fk_creation_model` FOREIGN KEY (`model_config_id`) REFERENCES `model_config` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `deepseek_credential` (
  `id` smallint NOT NULL,
  `ciphertext` varbinary(1100) DEFAULT NULL,
  PRIMARY KEY (`id`),
  CONSTRAINT `deepseek_credential_chk_1` CHECK ((`id` = 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `flyway_schema_history` (
  `installed_rank` int NOT NULL,
  `version` varchar(50) DEFAULT NULL,
  `description` varchar(200) NOT NULL,
  `type` varchar(20) NOT NULL,
  `script` varchar(1000) NOT NULL,
  `checksum` int DEFAULT NULL,
  `installed_by` varchar(100) NOT NULL,
  `installed_on` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `execution_time` int NOT NULL,
  `success` tinyint(1) NOT NULL,
  PRIMARY KEY (`installed_rank`),
  KEY `flyway_schema_history_s_idx` (`success`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `model_config` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `config_key` varchar(100) NOT NULL,
  `version_no` int unsigned NOT NULL,
  `provider` varchar(100) NOT NULL,
  `model_name` varchar(150) NOT NULL,
  `endpoint` varchar(512) NOT NULL,
  `settings_json` json DEFAULT NULL,
  `credential_ref` varchar(255) DEFAULT NULL,
  `credential_ciphertext` varbinary(4096) DEFAULT NULL,
  `created_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_model_config_version` (`config_key`,`version_no`),
  CONSTRAINT `ck_model_credential` CHECK (((`credential_ref` is null) or (`credential_ciphertext` is null)))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `page_view_event` (
  `event_id` binary(16) NOT NULL,
  `page_key` varchar(100) NOT NULL,
  `account_id` bigint DEFAULT NULL,
  `created_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`event_id`),
  KEY `ix_page_view_created` (`created_at`),
  KEY `fk_page_view_account` (`account_id`),
  CONSTRAINT `fk_page_view_account` FOREIGN KEY (`account_id`) REFERENCES `account` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `report` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `reporter_id` bigint NOT NULL,
  `target_submission_id` bigint DEFAULT NULL,
  `target_comment_id` bigint DEFAULT NULL,
  `target_snapshot` json NOT NULL,
  `reason` text NOT NULL,
  `status` enum('PENDING_REVIEW','PENDING_MANUAL','PENDING_ACTION','CLOSED') NOT NULL DEFAULT 'PENDING_REVIEW',
  `resolution` text,
  `closed_by` bigint DEFAULT NULL,
  `closed_at` datetime(6) DEFAULT NULL,
  `created_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_report_submission` (`reporter_id`,`target_submission_id`),
  UNIQUE KEY `uq_report_comment` (`reporter_id`,`target_comment_id`),
  KEY `ix_report_pending` (`status`,`created_at`,`id`),
  KEY `fk_report_submission` (`target_submission_id`),
  KEY `fk_report_comment` (`target_comment_id`),
  KEY `fk_report_closer` (`closed_by`),
  CONSTRAINT `fk_report_closer` FOREIGN KEY (`closed_by`) REFERENCES `account` (`id`),
  CONSTRAINT `fk_report_comment` FOREIGN KEY (`target_comment_id`) REFERENCES `comment` (`id`),
  CONSTRAINT `fk_report_reporter` FOREIGN KEY (`reporter_id`) REFERENCES `account` (`id`),
  CONSTRAINT `fk_report_submission` FOREIGN KEY (`target_submission_id`) REFERENCES `work_submission` (`id`),
  CONSTRAINT `ck_report_target` CHECK (((`target_submission_id` is null) <> (`target_comment_id` is null)))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `review_result` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `task_id` bigint NOT NULL,
  `attempt_no` int unsigned NOT NULL,
  `verdict` enum('APPROVED','REJECTED','INCONCLUSIVE','ERROR') NOT NULL,
  `service_version` varchar(64) NOT NULL,
  `rule_version` varchar(64) NOT NULL,
  `evidence_json` json DEFAULT NULL,
  `detail` text,
  `created_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_review_result_attempt` (`task_id`,`attempt_no`),
  CONSTRAINT `fk_review_result_task` FOREIGN KEY (`task_id`) REFERENCES `review_task` (`id`),
  CONSTRAINT `ck_review_attempt_no` CHECK ((`attempt_no` > 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `review_task` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `submission_id` bigint DEFAULT NULL,
  `comment_id` bigint DEFAULT NULL,
  `report_id` bigint DEFAULT NULL,
  `service_version` varchar(64) NOT NULL,
  `rule_version` varchar(64) NOT NULL,
  `policy_snapshot` json NOT NULL,
  `status` enum('PENDING','RUNNING','SUCCEEDED','FAILED') NOT NULL DEFAULT 'PENDING',
  `attempt_count` int unsigned NOT NULL DEFAULT '0',
  `available_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `lease_until` datetime(6) DEFAULT NULL,
  `claim_token` binary(16) DEFAULT NULL,
  `created_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `finished_at` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_review_submission` (`submission_id`),
  UNIQUE KEY `uq_review_comment` (`comment_id`),
  UNIQUE KEY `uq_review_report` (`report_id`),
  KEY `ix_review_available` (`status`,`available_at`,`id`),
  KEY `ix_review_lease` (`status`,`lease_until`,`id`),
  CONSTRAINT `fk_review_comment` FOREIGN KEY (`comment_id`) REFERENCES `comment` (`id`),
  CONSTRAINT `fk_review_report` FOREIGN KEY (`report_id`) REFERENCES `report` (`id`),
  CONSTRAINT `fk_review_submission` FOREIGN KEY (`submission_id`) REFERENCES `work_submission` (`id`),
  CONSTRAINT `ck_review_target` CHECK (((((`submission_id` is not null) + (`comment_id` is not null)) + (`report_id` is not null)) = 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `template_version` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `template_id` bigint NOT NULL,
  `version_no` int unsigned NOT NULL,
  `asset_key` varchar(512) NOT NULL,
  `asset_sha256` binary(32) NOT NULL,
  `canvas_width` int unsigned NOT NULL,
  `canvas_height` int unsigned NOT NULL,
  `layout_version` varchar(64) NOT NULL,
  `layout_json` json NOT NULL,
  `created_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_template_version_no` (`template_id`,`version_no`),
  UNIQUE KEY `uq_template_version_owner` (`template_id`,`id`),
  CONSTRAINT `fk_template_version_template` FOREIGN KEY (`template_id`) REFERENCES `zodiac_template` (`id`),
  CONSTRAINT `ck_template_dimensions` CHECK (((`canvas_width` > 0) and (`canvas_height` > 0)))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `text_review_audit` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `actor_id` bigint NOT NULL,
  `work_id` bigint DEFAULT NULL,
  `scope` varchar(24) NOT NULL,
  `decision` varchar(16) NOT NULL,
  `category` varchar(24) NOT NULL,
  `rule_id` bigint DEFAULT NULL,
  `created_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `matched_normalized_word` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `ix_text_review_created` (`created_at`,`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `work` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `author_id` bigint NOT NULL,
  `draft_revision_id` bigint DEFAULT NULL,
  `latest_submission_id` bigint DEFAULT NULL,
  `public_submission_id` bigint DEFAULT NULL,
  `publish_requested` tinyint(1) NOT NULL DEFAULT '0',
  `publication_restricted` tinyint(1) NOT NULL DEFAULT '0',
  `publication_generation` bigint unsigned NOT NULL DEFAULT '0',
  `published_at` datetime(6) DEFAULT NULL,
  `is_visible` tinyint GENERATED ALWAYS AS ((`public_submission_id` is not null)) STORED,
  `created_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `updated_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  KEY `ix_work_author_updated` (`author_id`,`updated_at`,`id`),
  KEY `ix_work_square` (`is_visible`,`published_at`,`id`),
  KEY `fk_work_draft` (`id`,`draft_revision_id`),
  KEY `fk_work_latest_submission` (`id`,`latest_submission_id`),
  KEY `fk_work_public_submission` (`id`,`public_submission_id`),
  CONSTRAINT `fk_work_author` FOREIGN KEY (`author_id`) REFERENCES `account` (`id`),
  CONSTRAINT `fk_work_draft` FOREIGN KEY (`id`, `draft_revision_id`) REFERENCES `work_revision` (`work_id`, `id`),
  CONSTRAINT `fk_work_latest_submission` FOREIGN KEY (`id`, `latest_submission_id`) REFERENCES `work_submission` (`work_id`, `id`),
  CONSTRAINT `fk_work_public_submission` FOREIGN KEY (`id`, `public_submission_id`) REFERENCES `work_submission` (`work_id`, `id`),
  CONSTRAINT `ck_work_publication` CHECK ((((`public_submission_id` is null) and (`published_at` is null)) or ((`public_submission_id` is not null) and (`published_at` is not null) and (`publish_requested` = true) and (`publication_restricted` = false))))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `work_like` (
  `work_id` bigint NOT NULL,
  `account_id` bigint NOT NULL,
  `created_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`work_id`,`account_id`),
  KEY `fk_like_account` (`account_id`),
  CONSTRAINT `fk_like_account` FOREIGN KEY (`account_id`) REFERENCES `account` (`id`),
  CONSTRAINT `fk_like_work` FOREIGN KEY (`work_id`) REFERENCES `work` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `work_revision` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `work_id` bigint NOT NULL,
  `revision_no` bigint unsigned NOT NULL,
  `upper_line` text NOT NULL,
  `lower_line` text NOT NULL,
  `theme` varchar(255) DEFAULT NULL,
  `rhyme_standard` enum('PINGSHUI','ZHONGHUA_NEW') NOT NULL,
  `template_version_id` bigint DEFAULT NULL,
  `created_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `title` varchar(20) DEFAULT NULL,
  `description` varchar(300) DEFAULT NULL,
  `text_checked_at` datetime(6) DEFAULT NULL,
  `square_category` varchar(24) DEFAULT NULL,
  `square_meaning` varchar(24) DEFAULT NULL,
  `square_animal` varchar(8) DEFAULT NULL,
  `square_form` varchar(24) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_work_revision_no` (`work_id`,`revision_no`),
  UNIQUE KEY `uq_work_revision_owner` (`work_id`,`id`),
  KEY `fk_revision_template` (`template_version_id`),
  KEY `ix_revision_category` (`square_category`,`id`),
  CONSTRAINT `fk_revision_template` FOREIGN KEY (`template_version_id`) REFERENCES `template_version` (`id`),
  CONSTRAINT `fk_revision_work` FOREIGN KEY (`work_id`) REFERENCES `work` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `work_submission` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `work_id` bigint NOT NULL,
  `revision_id` bigint NOT NULL,
  `submission_no` bigint unsigned NOT NULL,
  `publication_generation` bigint unsigned NOT NULL,
  `submission_type` enum('INITIAL','EDIT','REPUBLISH') NOT NULL,
  `status` enum('PENDING','APPROVED','REJECTED','FAILED') NOT NULL DEFAULT 'PENDING',
  `created_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `reviewed_at` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_work_submission_no` (`work_id`,`submission_no`),
  UNIQUE KEY `uq_work_submission_owner` (`work_id`,`id`),
  KEY `fk_submission_revision` (`work_id`,`revision_id`),
  CONSTRAINT `fk_submission_revision` FOREIGN KEY (`work_id`, `revision_id`) REFERENCES `work_revision` (`work_id`, `id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `zodiac_template` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `zodiac_code` enum('RAT','OX','TIGER','RABBIT','DRAGON','SNAKE','HORSE','GOAT','MONKEY','ROOSTER','DOG','PIG') NOT NULL,
  `enabled` tinyint(1) NOT NULL DEFAULT '0',
  `current_version_id` bigint DEFAULT NULL,
  `created_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `updated_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_template_zodiac` (`zodiac_code`),
  KEY `fk_template_current_version` (`id`,`current_version_id`),
  CONSTRAINT `fk_template_current_version` FOREIGN KEY (`id`, `current_version_id`) REFERENCES `template_version` (`template_id`, `id`),
  CONSTRAINT `ck_template_enabled` CHECK (((`enabled` = false) or (`current_version_id` is not null)))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;


SET NAMES utf8mb4;
START TRANSACTION;
INSERT INTO flyway_schema_history (installed_rank,version,description,type,script,checksum,installed_by,execution_time,success) VALUES (1, '2', '<< Flyway Baseline >>', 'BASELINE', '<< Flyway Baseline >>', NULL, 'demo', 0, 1);
INSERT INTO flyway_schema_history (installed_rank,version,description,type,script,checksum,installed_by,execution_time,success) VALUES (2, '3', 'add work title and description', 'SQL', 'V3__add_work_title_and_description.sql', -520674147, 'demo', 0, 1);
INSERT INTO flyway_schema_history (installed_rank,version,description,type,script,checksum,installed_by,execution_time,success) VALUES (3, '4', 'track zodiac template updates', 'SQL', 'V4__track_zodiac_template_updates.sql', -1964023058, 'demo', 0, 1);
INSERT INTO flyway_schema_history (installed_rank,version,description,type,script,checksum,installed_by,execution_time,success) VALUES (4, '5', 'add text review audit', 'SQL', 'V5__add_text_review_audit.sql', 876348731, 'demo', 0, 1);
INSERT INTO flyway_schema_history (installed_rank,version,description,type,script,checksum,installed_by,execution_time,success) VALUES (5, '6', 'retain matched rule', 'SQL', 'V6__retain_matched_rule.sql', -1371780353, 'demo', 0, 1);
INSERT INTO flyway_schema_history (installed_rank,version,description,type,script,checksum,installed_by,execution_time,success) VALUES (6, '7', 'create account follow', 'SQL', 'V7__create_account_follow.sql', 1045050039, 'demo', 0, 1);
INSERT INTO flyway_schema_history (installed_rank,version,description,type,script,checksum,installed_by,execution_time,success) VALUES (7, '8', 'add work category', 'SQL', 'V8__add_work_category.sql', -1264642934, 'demo', 0, 1);
INSERT INTO flyway_schema_history (installed_rank,version,description,type,script,checksum,installed_by,execution_time,success) VALUES (8, '9', 'group square filters', 'SQL', 'V9__group_square_filters.sql', 1214149824, 'demo', 0, 1);
INSERT INTO flyway_schema_history (installed_rank,version,description,type,script,checksum,installed_by,execution_time,success) VALUES (9, '10', 'add public author profile', 'SQL', 'V10__add_public_author_profile.sql', -1529026950, 'demo', 0, 1);
INSERT INTO flyway_schema_history (installed_rank,version,description,type,script,checksum,installed_by,execution_time,success) VALUES (10, '11', 'deepseek credential', 'SQL', 'V11__deepseek_credential.sql', 1507766239, 'demo', 0, 1);
INSERT INTO deepseek_credential (id,ciphertext) VALUES (1, NULL);
INSERT INTO model_config (id,config_key,version_no,provider,model_name,endpoint,settings_json,credential_ref) VALUES (1, 'deepseek', 1, 'DEEPSEEK', 'deepseek-flash', 'https://api.deepseek.com/chat/completions', '{"maxTokens":1800}', 'db:deepseek_credential');
INSERT INTO active_model (id,model_config_id) VALUES (1, 1);
INSERT INTO zodiac_template (id,zodiac_code) VALUES (1, 'RAT');
INSERT INTO template_version (id,template_id,version_no,asset_key,asset_sha256,canvas_width,canvas_height,layout_version,layout_json) VALUES (1, 1, 1, 'a04a3b19d9d407cbb72f17cef5e83741557e8f021ce51cf13657b6bf66db277d.png', UNHEX('a04a3b19d9d407cbb72f17cef5e83741557e8f021ce51cf13657b6bf66db277d'), 1800, 1500, 'vertical-v2', '{"ink":16773304,"left":{"x":360,"y":210,"width":288,"height":1080},"right":{"x":1152,"y":210,"width":288,"height":1080},"width":1800,"height":1500,"version":"vertical-v2","capacity":32,"maximumFontSize":88}');
UPDATE zodiac_template SET enabled=TRUE,current_version_id=1 WHERE id=1;
INSERT INTO zodiac_template (id,zodiac_code) VALUES (2, 'GOAT');
INSERT INTO template_version (id,template_id,version_no,asset_key,asset_sha256,canvas_width,canvas_height,layout_version,layout_json) VALUES (2, 2, 1, '805814ae78f5c16476297f5526a0c442094def3d9dcc0f15fd7e96d546c0e58d.png', UNHEX('805814ae78f5c16476297f5526a0c442094def3d9dcc0f15fd7e96d546c0e58d'), 1800, 1500, 'vertical-v2', '{"ink":16773304,"left":{"x":360,"y":210,"width":288,"height":1080},"right":{"x":1152,"y":210,"width":288,"height":1080},"width":1800,"height":1500,"version":"vertical-v2","capacity":32,"maximumFontSize":88}');
UPDATE zodiac_template SET enabled=TRUE,current_version_id=2 WHERE id=2;
INSERT INTO zodiac_template (id,zodiac_code) VALUES (3, 'OX');
INSERT INTO template_version (id,template_id,version_no,asset_key,asset_sha256,canvas_width,canvas_height,layout_version,layout_json) VALUES (3, 3, 1, 'ffdc0e8ee74aa8d4a614adb090e3abd7fa756ce7966f3157c4ed1e265b7096f1.png', UNHEX('ffdc0e8ee74aa8d4a614adb090e3abd7fa756ce7966f3157c4ed1e265b7096f1'), 1800, 1500, 'vertical-v2', '{"ink":16773304,"left":{"x":360,"y":210,"width":288,"height":1080},"right":{"x":1152,"y":210,"width":288,"height":1080},"width":1800,"height":1500,"version":"vertical-v2","capacity":32,"maximumFontSize":88}');
UPDATE zodiac_template SET enabled=TRUE,current_version_id=3 WHERE id=3;
INSERT INTO zodiac_template (id,zodiac_code) VALUES (4, 'TIGER');
INSERT INTO template_version (id,template_id,version_no,asset_key,asset_sha256,canvas_width,canvas_height,layout_version,layout_json) VALUES (4, 4, 1, '3d205b9aad7e3f72b351695d381ef44791ad8c141117ac7e87fc084e08db6a19.png', UNHEX('3d205b9aad7e3f72b351695d381ef44791ad8c141117ac7e87fc084e08db6a19'), 1800, 1500, 'vertical-v2', '{"ink":16773304,"left":{"x":360,"y":210,"width":288,"height":1080},"right":{"x":1152,"y":210,"width":288,"height":1080},"width":1800,"height":1500,"version":"vertical-v2","capacity":32,"maximumFontSize":88}');
UPDATE zodiac_template SET enabled=TRUE,current_version_id=4 WHERE id=4;
INSERT INTO zodiac_template (id,zodiac_code) VALUES (5, 'RABBIT');
INSERT INTO template_version (id,template_id,version_no,asset_key,asset_sha256,canvas_width,canvas_height,layout_version,layout_json) VALUES (5, 5, 1, 'b3e9c33280f43e4c5d6382b4d73e4687ba74acbae19257c5bff2c9a613864e30.png', UNHEX('b3e9c33280f43e4c5d6382b4d73e4687ba74acbae19257c5bff2c9a613864e30'), 1800, 1500, 'vertical-v2', '{"ink":16773304,"left":{"x":360,"y":210,"width":288,"height":1080},"right":{"x":1152,"y":210,"width":288,"height":1080},"width":1800,"height":1500,"version":"vertical-v2","capacity":32,"maximumFontSize":88}');
UPDATE zodiac_template SET enabled=TRUE,current_version_id=5 WHERE id=5;
INSERT INTO zodiac_template (id,zodiac_code) VALUES (6, 'DRAGON');
INSERT INTO template_version (id,template_id,version_no,asset_key,asset_sha256,canvas_width,canvas_height,layout_version,layout_json) VALUES (6, 6, 1, '2b2fb1a6d4a6366fdb8058b5e1e159c4e350d84c85908254dc0a2ee096dbc3a6.png', UNHEX('2b2fb1a6d4a6366fdb8058b5e1e159c4e350d84c85908254dc0a2ee096dbc3a6'), 1800, 1500, 'vertical-v2', '{"ink":16773304,"left":{"x":360,"y":210,"width":288,"height":1080},"right":{"x":1152,"y":210,"width":288,"height":1080},"width":1800,"height":1500,"version":"vertical-v2","capacity":32,"maximumFontSize":88}');
UPDATE zodiac_template SET enabled=TRUE,current_version_id=6 WHERE id=6;
INSERT INTO zodiac_template (id,zodiac_code) VALUES (7, 'SNAKE');
INSERT INTO template_version (id,template_id,version_no,asset_key,asset_sha256,canvas_width,canvas_height,layout_version,layout_json) VALUES (7, 7, 1, '5e32c80c624c9f99360e6ac8f45fe0a4385542d0fed8d1dffdd894c32622aab4.png', UNHEX('5e32c80c624c9f99360e6ac8f45fe0a4385542d0fed8d1dffdd894c32622aab4'), 1800, 1500, 'vertical-v2', '{"ink":16773304,"left":{"x":360,"y":210,"width":288,"height":1080},"right":{"x":1152,"y":210,"width":288,"height":1080},"width":1800,"height":1500,"version":"vertical-v2","capacity":32,"maximumFontSize":88}');
UPDATE zodiac_template SET enabled=TRUE,current_version_id=7 WHERE id=7;
INSERT INTO zodiac_template (id,zodiac_code) VALUES (8, 'HORSE');
INSERT INTO template_version (id,template_id,version_no,asset_key,asset_sha256,canvas_width,canvas_height,layout_version,layout_json) VALUES (8, 8, 1, '2c0a1cbb1b1704b87ea4061ef2cc6f63459a00decd0cae85b0f91df6d3b8ab21.png', UNHEX('2c0a1cbb1b1704b87ea4061ef2cc6f63459a00decd0cae85b0f91df6d3b8ab21'), 1800, 1500, 'vertical-v2', '{"ink":16773304,"left":{"x":360,"y":210,"width":288,"height":1080},"right":{"x":1152,"y":210,"width":288,"height":1080},"width":1800,"height":1500,"version":"vertical-v2","capacity":32,"maximumFontSize":88}');
UPDATE zodiac_template SET enabled=TRUE,current_version_id=8 WHERE id=8;
INSERT INTO zodiac_template (id,zodiac_code) VALUES (9, 'MONKEY');
INSERT INTO template_version (id,template_id,version_no,asset_key,asset_sha256,canvas_width,canvas_height,layout_version,layout_json) VALUES (9, 9, 1, '42adf938a6204a8adb2001e15f289f6d89394b01f602b19e81b647a73113f14c.png', UNHEX('42adf938a6204a8adb2001e15f289f6d89394b01f602b19e81b647a73113f14c'), 1800, 1500, 'vertical-v2', '{"ink":16773304,"left":{"x":360,"y":210,"width":288,"height":1080},"right":{"x":1152,"y":210,"width":288,"height":1080},"width":1800,"height":1500,"version":"vertical-v2","capacity":32,"maximumFontSize":88}');
UPDATE zodiac_template SET enabled=TRUE,current_version_id=9 WHERE id=9;
INSERT INTO zodiac_template (id,zodiac_code) VALUES (10, 'ROOSTER');
INSERT INTO template_version (id,template_id,version_no,asset_key,asset_sha256,canvas_width,canvas_height,layout_version,layout_json) VALUES (10, 10, 1, 'af75d6f01a6c1b71a76b209753b622a0c7637720d4f4488f8c2116adb087d6db.png', UNHEX('af75d6f01a6c1b71a76b209753b622a0c7637720d4f4488f8c2116adb087d6db'), 1800, 1500, 'vertical-v2', '{"ink":16773304,"left":{"x":360,"y":210,"width":288,"height":1080},"right":{"x":1152,"y":210,"width":288,"height":1080},"width":1800,"height":1500,"version":"vertical-v2","capacity":32,"maximumFontSize":88}');
UPDATE zodiac_template SET enabled=TRUE,current_version_id=10 WHERE id=10;
INSERT INTO zodiac_template (id,zodiac_code) VALUES (11, 'DOG');
INSERT INTO template_version (id,template_id,version_no,asset_key,asset_sha256,canvas_width,canvas_height,layout_version,layout_json) VALUES (11, 11, 1, 'b15db2718b775f3ca99282f56ef5ee6a45f4936ea55924019b9c24561169129d.png', UNHEX('b15db2718b775f3ca99282f56ef5ee6a45f4936ea55924019b9c24561169129d'), 1800, 1500, 'vertical-v2', '{"ink":16773304,"left":{"x":360,"y":210,"width":288,"height":1080},"right":{"x":1152,"y":210,"width":288,"height":1080},"width":1800,"height":1500,"version":"vertical-v2","capacity":32,"maximumFontSize":88}');
UPDATE zodiac_template SET enabled=TRUE,current_version_id=11 WHERE id=11;
INSERT INTO zodiac_template (id,zodiac_code) VALUES (12, 'PIG');
INSERT INTO template_version (id,template_id,version_no,asset_key,asset_sha256,canvas_width,canvas_height,layout_version,layout_json) VALUES (12, 12, 1, 'd72a95a09931494873c69d4d5d4c3a0c3751f2dfeb7bd2b41b39221be83b1825.png', UNHEX('d72a95a09931494873c69d4d5d4c3a0c3751f2dfeb7bd2b41b39221be83b1825'), 1800, 1500, 'vertical-v2', '{"ink":16773304,"left":{"x":360,"y":210,"width":288,"height":1080},"right":{"x":1152,"y":210,"width":288,"height":1080},"width":1800,"height":1500,"version":"vertical-v2","capacity":32,"maximumFontSize":88}');
UPDATE zodiac_template SET enabled=TRUE,current_version_id=12 WHERE id=12;
INSERT INTO account (id,login_name,nickname,password_hash,role,status) VALUES (1, 'demo_1', '演示·春帖', '$2b$12$UbssB8vN/2KZdZow44taHeik6a0GPsKxd7ndI1Kxd0PyDDBaNJES6', 'USER', 'ACTIVE');
INSERT INTO account (id,login_name,nickname,password_hash,role,status) VALUES (2, 'demo_2', '演示·山窗', '$2b$12$UbjXE4WP8LzzeJfzzE3TA.mzdtoZXiDnGdbzJmNbDUSfPSxbiSHPi', 'USER', 'ACTIVE');
INSERT INTO account (id,login_name,nickname,password_hash,role,status) VALUES (3, 'demo_3', '演示·溪桥', '$2b$12$3MAVilB4kbTDFpVqVw6K6uE5STLjD1HPALx7cMdVsfCgQLs2K19sO', 'USER', 'ACTIVE');
INSERT INTO account (id,login_name,nickname,password_hash,role,status) VALUES (4, 'demo_4', '演示·灯市', '$2b$12$OCJhqN2U0o5wIBcdrsNqV.Lpfe8U4InGXBPwZIWpXAW1rFtk3WLr2', 'USER', 'ACTIVE');
INSERT INTO work (id,author_id) VALUES (1, 1);
INSERT INTO work_revision (id,work_id,revision_no,title,upper_line,lower_line,rhyme_standard,square_category,square_meaning,square_animal,square_form) VALUES (1, 1, 1, '檐前春信', '春风先绿门前柳', '晓雨初红岭上桃', 'PINGSHUI', '山水四时', '闲适寄情', '无', '七言');
INSERT INTO work_submission (id,work_id,revision_id,submission_no,publication_generation,submission_type,status) VALUES (1, 1, 1, 1, 1, 'INITIAL', 'APPROVED');
UPDATE work SET draft_revision_id=1,latest_submission_id=1,public_submission_id=1,publication_generation=1,publish_requested=TRUE,published_at=TIMESTAMPADD(HOUR,-11,UTC_TIMESTAMP()) WHERE id=1;
INSERT INTO work (id,author_id) VALUES (2, 1);
INSERT INTO work_revision (id,work_id,revision_no,title,upper_line,lower_line,rhyme_standard,square_category,square_meaning,square_animal,square_form) VALUES (2, 2, 1, '贴春联', '两扇柴门迎晓日', '一双巧手贴春联', 'PINGSHUI', '节庆民俗', '祈福纳吉', '无', '七言');
INSERT INTO work_submission (id,work_id,revision_id,submission_no,publication_generation,submission_type,status) VALUES (2, 2, 2, 1, 1, 'INITIAL', 'APPROVED');
UPDATE work SET draft_revision_id=2,latest_submission_id=2,public_submission_id=2,publication_generation=1,publish_requested=TRUE,published_at=TIMESTAMPADD(HOUR,-10,UTC_TIMESTAMP()) WHERE id=2;
INSERT INTO work (id,author_id) VALUES (3, 1);
INSERT INTO work_revision (id,work_id,revision_no,title,upper_line,lower_line,rhyme_standard,square_category,square_meaning,square_animal,square_form) VALUES (3, 3, 1, '围炉夜', '炉边笑语添年味', '窗外梅花报早春', 'PINGSHUI', '节庆民俗', '团圆思亲', '无', '七言');
INSERT INTO work_submission (id,work_id,revision_id,submission_no,publication_generation,submission_type,status) VALUES (3, 3, 3, 1, 1, 'INITIAL', 'APPROVED');
UPDATE work SET draft_revision_id=3,latest_submission_id=3,public_submission_id=3,publication_generation=1,publish_requested=TRUE,published_at=TIMESTAMPADD(HOUR,-9,UTC_TIMESTAMP()) WHERE id=3;
INSERT INTO work (id,author_id) VALUES (4, 2);
INSERT INTO work_revision (id,work_id,revision_no,title,upper_line,lower_line,rhyme_standard,square_category,square_meaning,square_animal,square_form) VALUES (4, 4, 1, '山房读雨', '隔竹听疏雨', '推窗见远山', 'PINGSHUI', '山水四时', '闲适寄情', '无', '五言');
INSERT INTO work_submission (id,work_id,revision_id,submission_no,publication_generation,submission_type,status) VALUES (4, 4, 4, 1, 1, 'INITIAL', 'APPROVED');
UPDATE work SET draft_revision_id=4,latest_submission_id=4,public_submission_id=4,publication_generation=1,publish_requested=TRUE,published_at=TIMESTAMPADD(HOUR,-8,UTC_TIMESTAMP()) WHERE id=4;
INSERT INTO work (id,author_id) VALUES (5, 2);
INSERT INTO work_revision (id,work_id,revision_no,title,upper_line,lower_line,rhyme_standard,square_category,square_meaning,square_animal,square_form) VALUES (5, 5, 1, '书灯', '一砚松烟留墨韵', '半窗竹影伴书声', 'PINGSHUI', '读书修身', '闲适寄情', '无', '七言');
INSERT INTO work_submission (id,work_id,revision_id,submission_no,publication_generation,submission_type,status) VALUES (5, 5, 5, 1, 1, 'INITIAL', 'APPROVED');
UPDATE work SET draft_revision_id=5,latest_submission_id=5,public_submission_id=5,publication_generation=1,publish_requested=TRUE,published_at=TIMESTAMPADD(HOUR,-7,UTC_TIMESTAMP()) WHERE id=5;
INSERT INTO work (id,author_id) VALUES (6, 2);
INSERT INTO work_revision (id,work_id,revision_no,title,upper_line,lower_line,rhyme_standard,square_category,square_meaning,square_animal,square_form) VALUES (6, 6, 1, '秋山晚望', '日落千峰收暮色', '风来一涧起松声', 'PINGSHUI', '山水四时', '闲适寄情', '无', '七言');
INSERT INTO work_submission (id,work_id,revision_id,submission_no,publication_generation,submission_type,status) VALUES (6, 6, 6, 1, 1, 'INITIAL', 'APPROVED');
UPDATE work SET draft_revision_id=6,latest_submission_id=6,public_submission_id=6,publication_generation=1,publish_requested=TRUE,published_at=TIMESTAMPADD(HOUR,-6,UTC_TIMESTAMP()) WHERE id=6;
INSERT INTO work (id,author_id) VALUES (7, 3);
INSERT INTO work_revision (id,work_id,revision_no,title,upper_line,lower_line,rhyme_standard,square_category,square_meaning,square_animal,square_form) VALUES (7, 7, 1, '渡口晨雾', '短棹轻分汀上雾', '长桥倒卧水中天', 'PINGSHUI', '山水四时', '闲适寄情', '无', '七言');
INSERT INTO work_submission (id,work_id,revision_id,submission_no,publication_generation,submission_type,status) VALUES (7, 7, 7, 1, 1, 'INITIAL', 'APPROVED');
UPDATE work SET draft_revision_id=7,latest_submission_id=7,public_submission_id=7,publication_generation=1,publish_requested=TRUE,published_at=TIMESTAMPADD(HOUR,-5,UTC_TIMESTAMP()) WHERE id=7;
INSERT INTO work (id,author_id) VALUES (8, 3);
INSERT INTO work_revision (id,work_id,revision_no,title,upper_line,lower_line,rhyme_standard,square_category,square_meaning,square_animal,square_form) VALUES (8, 8, 1, '小镇雨晴', '檐水初收青石巷', '酒旗斜映杏花村', 'PINGSHUI', '山水四时', '闲适寄情', '无', '七言');
INSERT INTO work_submission (id,work_id,revision_id,submission_no,publication_generation,submission_type,status) VALUES (8, 8, 8, 1, 1, 'INITIAL', 'APPROVED');
UPDATE work SET draft_revision_id=8,latest_submission_id=8,public_submission_id=8,publication_generation=1,publish_requested=TRUE,published_at=TIMESTAMPADD(HOUR,-4,UTC_TIMESTAMP()) WHERE id=8;
INSERT INTO work (id,author_id) VALUES (9, 3);
INSERT INTO work_revision (id,work_id,revision_no,title,upper_line,lower_line,rhyme_standard,square_category,square_meaning,square_animal,square_form) VALUES (9, 9, 1, '荷塘夏晚', '一池荷气侵凉席', '几处蛙声过短墙', 'PINGSHUI', '山水四时', '闲适寄情', '无', '七言');
INSERT INTO work_submission (id,work_id,revision_id,submission_no,publication_generation,submission_type,status) VALUES (9, 9, 9, 1, 1, 'INITIAL', 'APPROVED');
UPDATE work SET draft_revision_id=9,latest_submission_id=9,public_submission_id=9,publication_generation=1,publish_requested=TRUE,published_at=TIMESTAMPADD(HOUR,-3,UTC_TIMESTAMP()) WHERE id=9;
INSERT INTO work (id,author_id) VALUES (10, 4);
INSERT INTO work_revision (id,work_id,revision_no,title,upper_line,lower_line,rhyme_standard,square_category,square_meaning,square_animal,square_form) VALUES (10, 10, 1, '上元灯市', '万盏花灯争映月', '一街笑语共迎春', 'PINGSHUI', '节庆民俗', '祈福纳吉', '无', '七言');
INSERT INTO work_submission (id,work_id,revision_id,submission_no,publication_generation,submission_type,status) VALUES (10, 10, 10, 1, 1, 'INITIAL', 'APPROVED');
UPDATE work SET draft_revision_id=10,latest_submission_id=10,public_submission_id=10,publication_generation=1,publish_requested=TRUE,published_at=TIMESTAMPADD(HOUR,-2,UTC_TIMESTAMP()) WHERE id=10;
INSERT INTO work (id,author_id) VALUES (11, 4);
INSERT INTO work_revision (id,work_id,revision_no,title,upper_line,lower_line,rhyme_standard,square_category,square_meaning,square_animal,square_form) VALUES (11, 11, 1, '中秋庭院', '桂影摇窗迎满月', '茶烟绕案话丰年', 'PINGSHUI', '节庆民俗', '团圆思亲', '无', '七言');
INSERT INTO work_submission (id,work_id,revision_id,submission_no,publication_generation,submission_type,status) VALUES (11, 11, 11, 1, 1, 'INITIAL', 'APPROVED');
UPDATE work SET draft_revision_id=11,latest_submission_id=11,public_submission_id=11,publication_generation=1,publish_requested=TRUE,published_at=TIMESTAMPADD(HOUR,-1,UTC_TIMESTAMP()) WHERE id=11;
INSERT INTO work (id,author_id) VALUES (12, 4);
INSERT INTO work_revision (id,work_id,revision_no,title,upper_line,lower_line,rhyme_standard,square_category,square_meaning,square_animal,square_form) VALUES (12, 12, 1, '冬至归家', '雪落柴门添暮静', '汤温小灶待人归', 'PINGSHUI', '节庆民俗', '团圆思亲', '无', '七言');
INSERT INTO work_submission (id,work_id,revision_id,submission_no,publication_generation,submission_type,status) VALUES (12, 12, 12, 1, 1, 'INITIAL', 'APPROVED');
UPDATE work SET draft_revision_id=12,latest_submission_id=12,public_submission_id=12,publication_generation=1,publish_requested=TRUE,published_at=TIMESTAMPADD(HOUR,-0,UTC_TIMESTAMP()) WHERE id=12;
COMMIT;
